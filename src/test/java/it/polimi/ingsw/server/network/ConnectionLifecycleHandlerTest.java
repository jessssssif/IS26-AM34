package it.polimi.ingsw.server.network;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.shared.lobby.LobbyController;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link ConnectionLifecycleHandler}: when a connection
 * dies, the handler should propagate the disconnect to the right
 * server-side actor depending on whether the affected room is still
 * pre-game (lobby) or already in-game.
 *
 * <p>Note on casing: callers of {@link ServerConnectionRegistry#register}
 * pass the original {@code "Alice"}, but the registry stores nicknames
 * canonicalised to lowercase via {@code IdentityNormalizer}. Therefore
 * downstream verifications expect {@code "alice"} — that's what the
 * registry hands back to the lifecycle handler.
 */
class ConnectionLifecycleHandlerTest {

    private ServerConnectionRegistry registry;
    private ServerRoomDirectory roomDirectory;
    private LobbyController lobbyController;
    private ConnectionLifecycleHandler handler;

    @BeforeEach
    void setUp() {
        registry = new ServerConnectionRegistry();
        roomDirectory = mock(ServerRoomDirectory.class);
        lobbyController = mock(LobbyController.class);
        handler = new ConnectionLifecycleHandler(registry, roomDirectory, lobbyController);
    }

    @Test
    void connectionWithNoRoomDoesNothing() {
        ConnectionId id = new ConnectionId("c-1");
        registry.register(id, "Alice", mock(ClientEventSink.class), TransportType.TCP);
        // No bindRoom: the player never joined a room.

        handler.onConnectionLost(id);

        verifyNoInteractions(lobbyController);
        verifyNoInteractions(roomDirectory);
    }

    @Test
    void preGameDisconnectCallsLeaveRoom() {
        ConnectionId id = new ConnectionId("c-1");
        RoomId roomId = new RoomId("room-1");
        registry.register(id, "Alice", mock(ClientEventSink.class), TransportType.TCP);
        registry.bindRoom(id, roomId);
        // No active controller: the room is still pre-game.
        when(roomDirectory.getController(roomId)).thenReturn(Optional.empty());

        handler.onConnectionLost(id);

        verify(lobbyController, times(1)).leaveRoom("alice", roomId);
    }

    @Test
    void inGameDisconnectForcesTurnEnd() {
        ConnectionId id = new ConnectionId("c-1");
        RoomId roomId = new RoomId("room-1");
        GameStateController controller = mock(GameStateController.class);
        registry.register(id, "Alice", mock(ClientEventSink.class), TransportType.TCP);
        registry.bindRoom(id, roomId);
        when(roomDirectory.getController(roomId)).thenReturn(Optional.of(controller));

        handler.onConnectionLost(id);

        // The handler now marks the player offline (so subsequent rounds
        // skip their slot) instead of forcing a turn end directly — the
        // RoundController forces the auto-end via onPlayerDisconnected
        // if it was the player's current turn.
        verify(controller, times(1)).markDisconnected("alice");
        // Lobby is NOT touched in-game: the player stays in the room.
        verify(lobbyController, never()).leaveRoom(anyString(), any());
    }

    @Test
    void unknownConnectionIsHarmless() {
        // Connection never registered.
        handler.onConnectionLost(new ConnectionId("ghost"));

        verifyNoInteractions(lobbyController);
        verifyNoInteractions(roomDirectory);
    }

    @Test
    void exceptionsFromLobbyControllerAreSwallowed() {
        ConnectionId id = new ConnectionId("c-1");
        RoomId roomId = new RoomId("room-1");
        registry.register(id, "Alice", mock(ClientEventSink.class), TransportType.TCP);
        registry.bindRoom(id, roomId);
        when(roomDirectory.getController(roomId)).thenReturn(Optional.empty());
        doThrow(new IllegalStateException("boom"))
                .when(lobbyController).leaveRoom("alice", roomId);

        // Must not throw — the close-hook caller has no client to report to.
        handler.onConnectionLost(id);

        verify(lobbyController, times(1)).leaveRoom("alice", roomId);
    }
}
