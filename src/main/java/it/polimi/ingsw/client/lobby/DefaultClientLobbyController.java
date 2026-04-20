package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.client.view.ClientView;
import it.polimi.ingsw.shared.protocol.RoomId;

/**
 * Skeleton lobby client controller implementation.
 */
public class DefaultClientLobbyController implements ClientLobbyController {

    public DefaultClientLobbyController(
            ClientNetworkHandler networkHandler,
            ClientLobbyModel lobbyModel,
            ClientView view
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public RoomId createRoom(int targetPlayers) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void joinRoom(RoomId roomId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void leaveRoom(RoomId roomId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void setReady(RoomId roomId, boolean ready) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void startRoom(RoomId roomId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void refreshOpenRooms() {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
