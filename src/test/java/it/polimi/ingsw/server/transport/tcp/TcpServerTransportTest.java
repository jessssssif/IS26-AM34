package it.polimi.ingsw.server.transport.tcp;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.middleware.ServerExecutor;
import it.polimi.ingsw.server.middleware.ServerRequestRouter;
import it.polimi.ingsw.server.network.ConnectionLifecycleHandler;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyController;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link TcpServerTransport}: the transport itself is now thin,
 * delegating to {@link ServerRequestRouter}. We use a single-thread
 * {@link ServerExecutor} so each call to
 * {@link TcpServerTransport#handleLobbyRequest} / {@code handleRoomRequest}
 * lands on a deterministic worker; {@code Mockito.timeout(...)} waits for
 * the async submission to complete before verification.
 */
class TcpServerTransportTest {

    private static TcpServerTransport buildHandler(ServerConnectionRegistry registry,
                                                   LobbyController lobbyController,
                                                   ServerControllerApi controllerApi,
                                                   ServerExecutor executor) {
        ServerRequestRouter dispatcher = new ServerRequestRouter(
                registry, lobbyController, controllerApi, executor);
        ConnectionLifecycleHandler lifecycle = mock(ConnectionLifecycleHandler.class);
        LobbyView lobbyView = mock(LobbyView.class);
        return new TcpServerTransport(registry, dispatcher, new TcpMessageCodec(), lifecycle, lobbyView);
    }

    private static void awaitTermination(ServerExecutor executor) {
        executor.shutdown();
        try {
            // Result intentionally ignored: 1s is plenty for the assertions above;
            // if the pool is still busy here something has already gone wrong.
            //noinspection ResultOfMethodCallIgnored
            executor.getExecutor().awaitTermination(1, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void createRoomBindsNicknameAndDelegates() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        LobbyController lobbyController = mock(LobbyController.class);
        ServerControllerApi controllerApi = mock(ServerControllerApi.class);
        ServerExecutor executor = new ServerExecutor(1);
        TcpServerTransport handler = buildHandler(registry, lobbyController, controllerApi, executor);

        ConnectionId connectionId = new ConnectionId("c1");
        AtomicReference<NetworkResponse> pushedEvent = new AtomicReference<>();
        handler.registerClient(connectionId, null, pushedEvent::set, TransportType.TCP);

        when(lobbyController.createRoom(any(CreateRoomRequest.class))).thenReturn(new RoomId("room-7"));

        handler.handleLobbyRequest(
                connectionId,
                new NetworkRequest("CREATE_ROOM", "Alice", null, Map.of("targetPlayers", 3))
        );

        verify(lobbyController, timeout(1_000))
                .createRoom(new CreateRoomRequest("alice", 3));
        awaitTermination(executor);

        // Nickname is stored in canonical (lower-cased) form.
        assertEquals("alice", registry.getNickname(connectionId).orElseThrow());
        assertEquals(1, registry.getRoomSinks(new RoomId("room-7")).size());
    }

    @Test
    void listOpenRoomsPushesRoomList() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        LobbyController lobbyController = mock(LobbyController.class);
        ServerControllerApi controllerApi = mock(ServerControllerApi.class);
        ServerExecutor executor = new ServerExecutor(1);
        TcpServerTransport handler = buildHandler(registry, lobbyController, controllerApi, executor);

        ConnectionId connectionId = new ConnectionId("c2");
        AtomicReference<NetworkResponse> pushedEvent = new AtomicReference<>();
        handler.registerClient(connectionId, "Alice", pushedEvent::set, TransportType.TCP);

        when(lobbyController.listOpenRooms()).thenReturn(List.of());

        handler.handleLobbyRequest(
                connectionId,
                new NetworkRequest("LIST_OPEN_ROOMS", null, null, Map.of())
        );

        verify(lobbyController, timeout(1_000)).listOpenRooms();
        awaitTermination(executor);

        NetworkResponse event = pushedEvent.get();
        assertNotNull(event);
        assertEquals("ROOM_LIST", event.eventType());
        assertEquals("alice", event.recipientNickname());
        assertTrue(event.payload().containsKey("rooms"));
    }

    @Test
    void roomActionsRouteToGameController() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        LobbyController lobbyController = mock(LobbyController.class);
        ServerControllerApi controllerApi = mock(ServerControllerApi.class);
        ServerExecutor executor = new ServerExecutor(1);
        TcpServerTransport handler = buildHandler(registry, lobbyController, controllerApi, executor);

        ConnectionId connectionId = new ConnectionId("c3");
        handler.registerClient(connectionId, "Bob", event -> { /* noop */ }, TransportType.TCP);

        RoomId roomId = new RoomId("room-9");

        handler.handleRoomRequest(
                connectionId,
                roomId,
                new NetworkRequest("COLOR_CHOICE", null, roomId, Map.of("color", "BLUE"))
        );
        handler.handleRoomRequest(
                connectionId,
                roomId,
                new NetworkRequest("END_TURN", null, roomId, Map.of())
        );

        verify(controllerApi, timeout(1_000)).handleColorChoice("bob", Color.BLUE);
        verify(controllerApi, timeout(1_000)).handleEndTurn("bob");
        verify(controllerApi).handleColorChoice(eq("bob"), eq(Color.BLUE));
        awaitTermination(executor);
    }
}
