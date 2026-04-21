package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.shared.protocol.*;

import java.util.Map;
import java.util.Objects;

/**
 * Default lobby controller: encodes each action as a {@link NetworkRequest}
 * and sends it via the {@link ClientNetworkHandler}.
 * The server responds asynchronously; lobby state updates arrive via
 * {@link it.polimi.ingsw.client.handler.ClientEventDispatcher} →
 * {@link ClientLobbyViewAdapter}.
 */
public class DefaultClientLobbyController implements ClientLobbyController {

    private final ClientNetworkHandler networkHandler;
    private final ClientLobbyModel     lobbyModel;

    public DefaultClientLobbyController(
            ClientNetworkHandler networkHandler,
            ClientLobbyModel lobbyModel
    ) {
        this.networkHandler = Objects.requireNonNull(networkHandler);
        this.lobbyModel     = Objects.requireNonNull(lobbyModel);
    }

    @Override
    public RoomId createRoom(int targetPlayers) {
        networkHandler.sendLobbyRequest(new NetworkRequest(
                "CREATE_ROOM", lobbyModel.getNickname(), null,
                Map.of("targetPlayers", targetPlayers)));
        // The real RoomId arrives asynchronously via ROOM_CREATED event.
        return null;
    }

    @Override
    public void joinRoom(RoomId roomId) {
        networkHandler.sendLobbyRequest(new NetworkRequest(
                "JOIN_ROOM", lobbyModel.getNickname(), roomId,
                Map.of("roomId", roomId.value())));
    }

    @Override
    public void leaveRoom(RoomId roomId) {
        networkHandler.sendLobbyRequest(new NetworkRequest(
                "LEAVE_ROOM", lobbyModel.getNickname(), roomId,
                Map.of("roomId", roomId.value())));
    }

    @Override
    public void setReady(RoomId roomId, boolean ready) {
        networkHandler.sendLobbyRequest(new NetworkRequest(
                "MARK_READY", lobbyModel.getNickname(), roomId,
                Map.of("roomId", roomId.value(), "ready", ready)));
    }

    @Override
    public void startRoom(RoomId roomId) {
        networkHandler.sendLobbyRequest(new NetworkRequest(
                "START_ROOM", lobbyModel.getNickname(), roomId,
                Map.of("roomId", roomId.value())));
    }

    @Override
    public void refreshOpenRooms() {
        networkHandler.sendLobbyRequest(new NetworkRequest(
                "LIST_OPEN_ROOMS", lobbyModel.getNickname(), null, Map.of()));
    }
}
