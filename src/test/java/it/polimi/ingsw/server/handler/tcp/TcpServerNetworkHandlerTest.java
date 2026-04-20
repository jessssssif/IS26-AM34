package it.polimi.ingsw.server.handler.tcp;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.handler.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TcpServerNetworkHandlerTest {

    @Test
    void createRoomRequestBindsNicknameAndDelegatesToLobbyService() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        LobbyService lobbyService = mock(LobbyService.class);
        ServerControllerApi controllerApi = mock(ServerControllerApi.class);
        TcpServerNetworkHandler handler = new TcpServerNetworkHandler(
                registry,
                lobbyService,
                controllerApi,
                new TcpMessageCodec()
        );

        ConnectionId connectionId = new ConnectionId("c1");
        AtomicReference<NetworkEvent> pushedEvent = new AtomicReference<>();
        handler.registerClient(connectionId, null, pushedEvent::set, TransportType.TCP);

        when(lobbyService.createRoom(any(CreateRoomRequest.class))).thenReturn(new RoomId("room-7"));

        handler.handleLobbyRequest(
                connectionId,
                new NetworkRequest("CREATE_ROOM", "Alice", null, Map.of("targetPlayers", 3))
        );

        assertEquals("Alice", registry.getNickname(connectionId).orElseThrow());
        assertEquals(1, registry.getRoomSinks(new RoomId("room-7")).size());
        verify(lobbyService).createRoom(new CreateRoomRequest("Alice", 3, TransportType.TCP));
    }

    @Test
    void listOpenRoomsPushesRoomListEventToRequester() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        LobbyService lobbyService = mock(LobbyService.class);
        ServerControllerApi controllerApi = mock(ServerControllerApi.class);
        TcpServerNetworkHandler handler = new TcpServerNetworkHandler(
                registry,
                lobbyService,
                controllerApi,
                new TcpMessageCodec()
        );

        ConnectionId connectionId = new ConnectionId("c2");
        AtomicReference<NetworkEvent> pushedEvent = new AtomicReference<>();
        handler.registerClient(connectionId, "Alice", pushedEvent::set, TransportType.TCP);

        when(lobbyService.listOpenRooms()).thenReturn(List.of());

        handler.handleLobbyRequest(
                connectionId,
                new NetworkRequest("LIST_OPEN_ROOMS", null, null, Map.of())
        );

        NetworkEvent event = pushedEvent.get();
        assertNotNull(event);
        assertEquals("ROOM_LIST", event.eventType());
        assertEquals("Alice", event.recipientNickname());
        assertTrue(event.payload().containsKey("rooms"));
    }

    @Test
    void roomActionsRouteToGameController() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        LobbyService lobbyService = mock(LobbyService.class);
        ServerControllerApi controllerApi = mock(ServerControllerApi.class);
        TcpServerNetworkHandler handler = new TcpServerNetworkHandler(
                registry,
                lobbyService,
                controllerApi,
                new TcpMessageCodec()
        );

        ConnectionId connectionId = new ConnectionId("c3");
        handler.registerClient(connectionId, "Bob", event -> {
        }, TransportType.TCP);

        handler.handleRoomRequest(
                connectionId,
                null,
                new NetworkRequest("COLOR_CHOICE", null, null, Map.of("color", "BLUE"))
        );
        handler.handleRoomRequest(
                connectionId,
                null,
                new NetworkRequest("END_TURN", null, null, Map.of())
        );

        verify(controllerApi).handleColorChoice("Bob", Color.BLUE);
        verify(controllerApi).handleTurnEnd("Bob");
        verify(controllerApi).handleColorChoice(eq("Bob"), eq(Color.BLUE));
    }
}
