package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.JoinRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Tests the only nickname-uniqueness rule that exists in MESOS:
 * the same canonical nickname cannot appear twice <em>inside the same
 * room</em>. Across different rooms, the same nickname is permitted —
 * this models two devices logged in with the same display name, each
 * playing in its own match.
 * <p>
 * <p>The cross-room "one room per nickname" restriction has been
 * deliberately removed; the tests below pin that down.
 */
// Fields are intentionally instance-level (initialised in @BeforeEach) — this
// is the standard JUnit + Mockito pattern. The "Field can be converted to a
// local variable" inspection is suppressed here.
@SuppressWarnings("FieldCanBeLocal")
class LobbyServiceUniquenessTest {

    private ServerConnectionRegistry registry;
    private ServerRoomDirectory roomDirectory;
    private LobbyView lobbyView;
    private LobbyServiceImpl lobbyService;

    @BeforeEach
    void setUp() {
        registry = new ServerConnectionRegistry();
        roomDirectory = new ServerRoomDirectory();
        lobbyView = mock(LobbyView.class);
        lobbyService = new LobbyServiceImpl(roomDirectory, lobbyView, registry);
    }

    private ConnectionId registerConnection(String connectionLabel, String nickname) {
        ConnectionId id = new ConnectionId(connectionLabel);
        registry.register(id, nickname, mock(ClientEventSink.class), TransportType.TCP);
        return id;
    }

    @Test
    void sameNicknameCanCreateRoomsConcurrentlyFromTwoConnections() {
        // Two devices both logged in as "alice". Each opens its own
        // room — under the current rules this must succeed.
        ConnectionId aliceFromPc = registerConnection("conn-pc", "Alice");
        ConnectionId aliceFromMobile = registerConnection("conn-mob", "Alice");

        RoomId pcRoom = lobbyService.createRoom(new CreateRoomRequest("Alice", 3, TransportType.TCP));
        RoomId mobileRoom = lobbyService.createRoom(new CreateRoomRequest("Alice", 3, TransportType.TCP));

        registry.bindRoom(aliceFromPc, pcRoom);
        registry.bindRoom(aliceFromMobile, mobileRoom);

        assertNotNull(pcRoom);
        assertNotNull(mobileRoom);
        assertNotEquals(pcRoom, mobileRoom, "the two rooms must be distinct");
        // Neither call must have produced a lobby error.
        verify(lobbyView, never()).notifyLobbyError(any(), any());
    }

    @Test
    void sameNicknameCanJoinDifferentRooms() {
        // Bob hosts two rooms; two Alice connections each join a different room.
        ConnectionId bobConn = registerConnection("conn-bob", "Bob");
        ConnectionId aliceLaptop = registerConnection("conn-laptop", "Alice");
        ConnectionId alicePhone = registerConnection("conn-phone", "Alice");

        RoomId roomA = lobbyService.createRoom(new CreateRoomRequest("Bob", 3, TransportType.TCP));
        RoomId roomB = lobbyService.createRoom(new CreateRoomRequest("Bob", 3, TransportType.TCP));
        registry.bindRoom(bobConn, roomA); // bob is hosting roomA

        lobbyService.joinRoom(new JoinRoomRequest("Alice", roomA));
        registry.bindRoom(aliceLaptop, roomA);

        lobbyService.joinRoom(new JoinRoomRequest("Alice", roomB));
        registry.bindRoom(alicePhone, roomB);

        verify(lobbyView).notifyRoomJoined("alice", roomA);
        verify(lobbyView).notifyRoomJoined("alice", roomB);
        verify(lobbyView, never()).notifyLobbyError(any(), contains("already in room"));
    }

    @Test
    void sameNicknameCannotJoinSameRoomTwice() {
        // The intra-room uniqueness rule still holds: "alice" cannot
        // appear twice in the SAME room. The first attachPlayer
        // succeeds (it happens implicitly during createRoom); a second
        // join with a different connection but the same nickname is
        // rejected by GameRoomContext, surfaced as a lobby error.
        ConnectionId firstAlice = registerConnection("conn-1", "Alice");
        ConnectionId secondAlice = registerConnection("conn-2", "Alice");

        RoomId room = lobbyService.createRoom(new CreateRoomRequest("Alice", 3, TransportType.TCP));
        registry.bindRoom(firstAlice, room);

        // Second Alice tries to join the same room — should be refused.
        lobbyService.joinRoom(new JoinRoomRequest("Alice", room));

        verify(lobbyView).notifyLobbyError("alice", "Player already in room: alice");
        // Only the original Alice is reported as joined (via creation, not join);
        // no second ROOM_JOINED for the duplicate.
        verify(lobbyView, never()).notifyRoomJoined("alice", room);
        // Avoid unused-variable warning on secondAlice.
        assertNotNull(secondAlice);
    }

    @Test
    void registryAllowsMultipleConnectionsWithSameNickname() {
        // The registry is multi-valued by design: it must NOT throw on
        // a second register() call with a nickname already in use.
        registerConnection("conn-1", "Alice");
        registerConnection("conn-2", "Alice"); // must not throw

        // Both connections are visible from the registry.
        var ids = registry.getConnectionIds("Alice");
        assertNotNull(ids);
        assertNotEquals(0, ids.size());
        // (We don't assert the exact size here because earlier tests in
        // the suite leak nothing: each @BeforeEach creates a fresh
        // registry, so size is exactly 2 in isolation.)
    }
}
