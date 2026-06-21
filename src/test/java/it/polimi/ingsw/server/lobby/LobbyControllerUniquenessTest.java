package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * Nickname uniqueness: a nickname is unique among active connections, so
 * the server rejects a second connection using a nickname already in use.
 * The name is freed when its connection is unregistered, which lets a
 * disconnected player reconnect under the same nickname.
 */
@SuppressWarnings("FieldCanBeLocal")
class LobbyControllerUniquenessTest {

    private ServerConnectionRegistry registry;
    private ServerRoomDirectory roomDirectory;
    private LobbyView lobbyView;
    private LobbyControllerImpl lobbyController;

    @BeforeEach
    void setUp() {
        registry = new ServerConnectionRegistry();
        roomDirectory = new ServerRoomDirectory();
        lobbyView = mock(LobbyView.class);
        lobbyController = new LobbyControllerImpl(roomDirectory, lobbyView, registry);
    }

    private ConnectionId registerConnection(String connectionLabel, String nickname) {
        ConnectionId id = new ConnectionId(connectionLabel);
        registry.register(id, nickname, mock(ClientEventSink.class), TransportType.TCP);
        return id;
    }

    @Test
    void rejectsSecondConnectionWithSameNickname() {
        registerConnection("conn-pc", "Alice");
        assertThrows(IllegalArgumentException.class,
                () -> registerConnection("conn-mob", "Alice"),
                "A nickname already in use must be rejected when accepting the player");
    }

    @Test
    void uniquenessIsCaseInsensitive() {
        registerConnection("conn-1", "Alice");
        assertThrows(IllegalArgumentException.class,
                () -> registerConnection("conn-2", "alice"),
                "Uniqueness must hold on the canonical, case-insensitive nickname");
    }

    @Test
    void nicknameIsReusableAfterDisconnect() {
        ConnectionId first = registerConnection("conn-old", "Alice");
        registry.unregister(first);
        ConnectionId second = assertDoesNotThrow(() -> registerConnection("conn-new", "Alice"));
        assertEquals(Set.of(second), registry.getConnectionIds("Alice"),
                "After disconnect the name is free and held only by the new connection");
    }

    @Test
    void distinctNicknamesCreateDistinctRooms() {
        ConnectionId bob = registerConnection("conn-bob", "Bob");
        ConnectionId carol = registerConnection("conn-carol", "Carol");

        RoomId bobRoom = lobbyController.createRoom(new CreateRoomRequest("Bob", 3));
        RoomId carolRoom = lobbyController.createRoom(new CreateRoomRequest("Carol", 3));
        registry.bindRoom(bob, bobRoom);
        registry.bindRoom(carol, carolRoom);

        assertNotNull(bobRoom);
        assertNotNull(carolRoom);
        assertNotEquals(bobRoom, carolRoom, "the two rooms must be distinct");
    }
}
