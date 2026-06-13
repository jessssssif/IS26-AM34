package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.ServerProxy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * Tests for {@link DefaultClientLobbyController}, a thin wrapper that
 * forwards every lobby command to a {@link ServerProxy}.
 *
 * <p>Each test verifies that the controller delegates to the proxy with
 * the exact arguments it received, and nothing else. {@code createRoom}
 * is special-cased: the controller always returns {@code null} because the
 * real {@link RoomId} arrives later via an asynchronous {@code ROOM_CREATED}
 * event, not as a direct return value.
 */
class DefaultClientLobbyControllerTest {

    private ServerProxy serverProxy;
    private DefaultClientLobbyController controller;

    @BeforeEach
    void setUp() {
        serverProxy = mock(ServerProxy.class);
        ClientLobbyModel lobbyModel = new ClientLobbyModel("alice");
        controller = new DefaultClientLobbyController(serverProxy, lobbyModel);
    }

    @Test
    void constructorRejectsNullServerProxy() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientLobbyController(null, new ClientLobbyModel("alice")));
    }

    @Test
    void constructorRejectsNullLobbyModel() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientLobbyController(mock(ServerProxy.class), null));
    }

    @Test
    void createRoomForwardsTargetPlayersAndReturnsNull() {
        RoomId result = controller.createRoom(4);

        verify(serverProxy).createRoom(4);
        assertNull(result, "real RoomId arrives asynchronously via ROOM_CREATED, so createRoom returns null");
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void joinRoomForwardsRoomIdToProxy() {
        RoomId roomId = new RoomId("room-1");

        controller.joinRoom(roomId);

        verify(serverProxy).joinRoom(roomId);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void leaveRoomForwardsRoomIdToProxy() {
        RoomId roomId = new RoomId("room-2");

        controller.leaveRoom(roomId);

        verify(serverProxy).leaveRoom(roomId);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void setReadyForwardsRoomIdAndReadyFlagAsMarkReady() {
        RoomId roomId = new RoomId("room-3");

        controller.setReady(roomId, true);

        verify(serverProxy).markReady(roomId, true);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void setReadyForwardsFalseFlag() {
        RoomId roomId = new RoomId("room-3");

        controller.setReady(roomId, false);

        verify(serverProxy).markReady(roomId, false);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void startRoomForwardsRoomIdToProxy() {
        RoomId roomId = new RoomId("room-4");

        controller.startRoom(roomId);

        verify(serverProxy).startRoom(roomId);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void reconnectForwardsRoomIdToProxy() {
        RoomId roomId = new RoomId("room-5");

        controller.reconnect(roomId);

        verify(serverProxy).reconnect(roomId);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void refreshOpenRoomsCallsListOpenRoomsWithNoArguments() {
        controller.refreshOpenRooms();

        verify(serverProxy).listOpenRooms();
        verifyNoMoreInteractions(serverProxy);
    }
}
