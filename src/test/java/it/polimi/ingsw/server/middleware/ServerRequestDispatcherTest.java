package it.polimi.ingsw.server.middleware;

import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import it.polimi.ingsw.shared.protocol.Action;

/**
 * Tests for {@link ServerRequestDispatcher} focused on protocol-level
 * validation: unknown verbs, missing envelope/payload fields, scope
 * mismatches.
 * <p>
 * <p>The dispatcher's signature is
 * {@code dispatch(ConnectionId, String nickname, NetworkRequest)};
 * a fresh connection is registered in {@link #setUp()} so the
 * {@code bindRoom(connectionId, ...)} call inside the well-formed
 * {@code CREATE_ROOM} branch succeeds.
 */
// Fields are intentionally instance-level (initialised in @BeforeEach) — this
// is the standard JUnit + Mockito pattern. The "Field can be converted to a
// local variable" inspection is suppressed here.
@SuppressWarnings("FieldCanBeLocal")
class ServerRequestDispatcherTest {

    private ServerConnectionRegistry registry;
    private LobbyService lobbyService;
    private ServerControllerApi controllerApi;
    private ServerRequestDispatcher dispatcher;
    private ConnectionId aliceConn;
    private ConnectionId bobConn;

    @BeforeEach
    void setUp() {
        registry = new ServerConnectionRegistry();
        lobbyService = mock(LobbyService.class);
        controllerApi = mock(ServerControllerApi.class);
        dispatcher = new ServerRequestDispatcher(
                registry, lobbyService, controllerApi, new ServerExecutor(1));
        // Pre-register two connections so dispatch's bindRoom calls
        // succeed without "Unknown connection" failures.
        aliceConn = new ConnectionId("conn-alice");
        bobConn = new ConnectionId("conn-bob");
        registry.register(aliceConn, "Alice", mock(ClientEventSink.class), TransportType.TCP);
        registry.register(bobConn, "Bob", mock(ClientEventSink.class), TransportType.TCP);
    }

    @Test
    void unknownActionIsRejectedWithProtocolError() {
        NetworkRequest bad = new NetworkRequest("FLY_TO_THE_MOON", "Alice", null, Map.of());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> dispatcher.dispatch(aliceConn, "Alice", bad));
        assertTrue(ex.getMessage().contains("unknown action"),
                () -> "Got: " + ex.getMessage());
        verify(lobbyService, never()).createRoom(any());
        verify(controllerApi, never()).handleTurnEnd(any());
    }

    @Test
    void createRoomMissingTargetPlayersIsRejected() {
        NetworkRequest bad = new NetworkRequest("CREATE_ROOM", "Alice", null, Map.of());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> dispatcher.dispatch(aliceConn, "Alice", bad));
        assertTrue(ex.getMessage().contains("targetPlayers"),
                () -> "Got: " + ex.getMessage());
        verify(lobbyService, never()).createRoom(any());
    }

    @Test
    void joinRoomMissingRoomIdIsRejected() {
        NetworkRequest bad = new NetworkRequest("JOIN_ROOM", "Alice", null, Map.of());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> dispatcher.dispatch(aliceConn, "Alice", bad));
        assertTrue(ex.getMessage().contains("roomId"),
                () -> "Got: " + ex.getMessage());
        verify(lobbyService, never()).joinRoom(any());
    }

    @Test
    void pickCardMissingPositionIsRejected() {
        NetworkRequest bad = new NetworkRequest("PICK_CARD", "Bob",
                new RoomId("r1"), Map.of("fromUpperRow", true));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> dispatcher.dispatch(bobConn, "Bob", bad));
        assertTrue(ex.getMessage().contains("position"),
                () -> "Got: " + ex.getMessage());
        verify(controllerApi, never()).handleCardPickByPosition(any(), anyBool(), anyInt());
    }

    @Test
    void wellFormedCreateRoomReachesLobbyService() {
        when(lobbyService.createRoom(any(CreateRoomRequest.class))).thenReturn(new RoomId("r-1"));
        NetworkRequest good = new NetworkRequest("CREATE_ROOM", "Alice", null,
                Map.of("targetPlayers", 3));

        dispatcher.dispatch(aliceConn, "Alice", good);

        verify(lobbyService).createRoom(new CreateRoomRequest("Alice", 3));
    }

    @Test
    void wellFormedEndTurnReachesController() {
        NetworkRequest good = new NetworkRequest("END_TURN", "Bob",
                new RoomId("r1"), Map.of());

        dispatcher.dispatch(bobConn, "Bob", good);

        verify(controllerApi).handleTurnEnd("Bob");
    }

    @Test
    void joinRoomBindsConnectionOnlyWhenJoinSucceeds() {
        RoomId roomId = new RoomId("room-42");
        when(lobbyService.joinRoom(any())).thenReturn(false).thenReturn(true);

        NetworkRequest join = new NetworkRequest("JOIN_ROOM", "Alice", roomId, Map.of());

        dispatcher.dispatch(aliceConn, "Alice", join);
        assertTrue(registry.getRoomOf(aliceConn).isEmpty(),
                "Connection must stay unbound when join is rejected");

        dispatcher.dispatch(aliceConn, "Alice", join);
        assertEquals(roomId, registry.getRoomOf(aliceConn).orElse(null),
                "Connection must be bound only after a successful join");
    }

    @Test
    void leaveRoomUnbindsConnectionOnlyWhenLeaveSucceeds() {
        RoomId roomId = new RoomId("room-7");
        registry.bindRoom(aliceConn, roomId);
        when(lobbyService.leaveRoom("Alice", roomId)).thenReturn(false).thenReturn(true);

        NetworkRequest leave = new NetworkRequest("LEAVE_ROOM", "Alice", roomId, Map.of());

        dispatcher.dispatch(aliceConn, "Alice", leave);
        assertEquals(roomId, registry.getRoomOf(aliceConn).orElse(null),
                "Connection must remain bound when leave is rejected");

        dispatcher.dispatch(aliceConn, "Alice", leave);
        assertTrue(registry.getRoomOf(aliceConn).isEmpty(),
                "Connection must be unbound after a successful leave");
    }

    @Test
    void wireValuesMatchEnumNames() {
        // Sanity: every enum constant must round-trip through its wire form.
        for (var action : Action.values()) {
            assertEquals(action,
                    Action.fromWire(action.wire()).orElseThrow());
        }
    }

    private static boolean anyBool() {
        return anyBoolean();
    }
}
