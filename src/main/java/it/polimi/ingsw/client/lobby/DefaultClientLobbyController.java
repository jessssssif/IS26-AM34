package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.protocol.ServerProxy;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.Objects;

/**
 * Default lobby controller: thin wrapper over {@link ServerProxy}.
 * Translates {@code createRoom} / {@code joinRoom} / ... into proxy
 * calls; envelope construction lives in the proxy. Incoming events
 * are applied by {@link ClientLobbyEventApplier}, not here.
 */
public class DefaultClientLobbyController implements ClientLobbyController {

    private final ServerProxy serverProxy;
    /** Held for contract symmetry; not consumed by any method here. */
    @SuppressWarnings({"unused", "FieldCanBeLocal"})
    private final ClientLobbyModel lobbyModel;

    public DefaultClientLobbyController(ServerProxy serverProxy, ClientLobbyModel lobbyModel) {
        this.serverProxy = Objects.requireNonNull(serverProxy, "serverProxy");
        this.lobbyModel = Objects.requireNonNull(lobbyModel, "lobbyModel");
    }

    @Override
    public RoomId createRoom(int targetPlayers) {
        serverProxy.createRoom(targetPlayers);
        // The real RoomId arrives asynchronously via ROOM_CREATED event.
        return null;
    }

    @Override public void joinRoom(RoomId roomId) { serverProxy.joinRoom(roomId); }
    @Override public void leaveRoom(RoomId roomId) { serverProxy.leaveRoom(roomId); }
    @Override public void setReady(RoomId roomId, boolean ready) { serverProxy.markReady(roomId, ready); }
    @Override public void startRoom(RoomId roomId) { serverProxy.startRoom(roomId); }
    @Override public void reconnect(RoomId roomId) { serverProxy.reconnect(roomId); }
    @Override public void refreshOpenRooms() { serverProxy.listOpenRooms(); }
}
