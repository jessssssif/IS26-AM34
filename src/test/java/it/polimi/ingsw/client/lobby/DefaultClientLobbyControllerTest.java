package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.VirtualServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * Tests for {@link DefaultClientLobbyController}, a thin wrapper that
 * forwards every lobby command to a {@link VirtualServer}.
 *
 * <p>Each test verifies that the controller delegates to the proxy with
 * the exact arguments it received, and nothing else. {@code createRoom}
 * is special-cased: the controller always returns {@code null} because the
 * real {@link RoomId} arrives later via an asynchronous {@code ROOM_CREATED}
 * event, not as a direct return value.
 */
class DefaultClientLobbyControllerTest {

    private VirtualServer virtualServer;
    private DefaultClientLobbyController controller;

    @BeforeEach
    void setUp() {
        virtualServer = mock(VirtualServer.class);
        ClientLobbyModel lobbyModel = new ClientLobbyModel("alice");
        controller = new DefaultClientLobbyController(virtualServer, lobbyModel);
    }

    @Test
    void constructorRejectsNullVirtualServer() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientLobbyController(null, new ClientLobbyModel("alice")));
    }

    @Test
    void constructorRejectsNullLobbyModel() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientLobbyController(mock(VirtualServer.class), null));
    }

    @Test
    void createRoomForwardsTargetPlayersAndReturnsNull() {
        RoomId result = controller.createRoom(4);

        verify(virtualServer).createRoom(4);
        assertNull(result, "real RoomId arrives asynchronously via ROOM_CREATED, so createRoom returns null");
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void joinRoomForwardsRoomIdToProxy() {
        RoomId roomId = new RoomId("room-1");

        controller.joinRoom(roomId);

        verify(virtualServer).joinRoom(roomId);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void leaveRoomForwardsRoomIdToProxy() {
        RoomId roomId = new RoomId("room-2");

        controller.leaveRoom(roomId);

        verify(virtualServer).leaveRoom(roomId);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void setReadyForwardsRoomIdAndReadyFlagAsMarkReady() {
        RoomId roomId = new RoomId("room-3");

        controller.setReady(roomId, true);

        verify(virtualServer).markReady(roomId, true);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void setReadyForwardsFalseFlag() {
        RoomId roomId = new RoomId("room-3");

        controller.setReady(roomId, false);

        verify(virtualServer).markReady(roomId, false);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void startRoomForwardsRoomIdToProxy() {
        RoomId roomId = new RoomId("room-4");

        controller.startRoom(roomId);

        verify(virtualServer).startRoom(roomId);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void reconnectForwardsRoomIdToProxy() {
        RoomId roomId = new RoomId("room-5");

        controller.reconnect(roomId);

        verify(virtualServer).reconnect(roomId);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void refreshOpenRoomsCallsListOpenRoomsWithNoArguments() {
        controller.refreshOpenRooms();

        verify(virtualServer).listOpenRooms();
        verifyNoMoreInteractions(virtualServer);
    }
}
