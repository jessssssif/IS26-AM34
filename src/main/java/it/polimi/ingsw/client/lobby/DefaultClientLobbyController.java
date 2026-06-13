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

    /**
     * @param serverProxy the proxy used to forward every command to the server
     * @param lobbyModel  the lobby model for this session (kept for contract
     *                     symmetry with other controllers; not read here —
     *                     state updates flow through {@link ClientLobbyEventApplier})
     */
    public DefaultClientLobbyController(ServerProxy serverProxy, ClientLobbyModel lobbyModel) {
        this.serverProxy = Objects.requireNonNull(serverProxy, "serverProxy");
        this.lobbyModel = Objects.requireNonNull(lobbyModel, "lobbyModel");
    }

    /**
     * Forwards to {@code serverProxy.createRoom}. Always returns
     * {@code null}: the real {@link RoomId} arrives asynchronously via a
     * {@code ROOM_CREATED} event, applied to {@link ClientLobbyModel} by
     * {@link ClientLobbyEventApplier}.
     */
    @Override
    public RoomId createRoom(int targetPlayers) {
        serverProxy.createRoom(targetPlayers);
        // The real RoomId arrives asynchronously via ROOM_CREATED event.
        return null;
    }

    /** Forwards to {@code serverProxy.joinRoom}. */
    @Override public void joinRoom(RoomId roomId) { serverProxy.joinRoom(roomId); }
    /** Forwards to {@code serverProxy.leaveRoom}. */
    @Override public void leaveRoom(RoomId roomId) { serverProxy.leaveRoom(roomId); }
    /** Forwards to {@code serverProxy.markReady}. */
    @Override public void setReady(RoomId roomId, boolean ready) { serverProxy.markReady(roomId, ready); }
    /** Forwards to {@code serverProxy.startRoom}. */
    @Override public void startRoom(RoomId roomId) { serverProxy.startRoom(roomId); }
    /** Forwards to {@code serverProxy.reconnect}. */
    @Override public void reconnect(RoomId roomId) { serverProxy.reconnect(roomId); }
    /** Forwards to {@code serverProxy.listOpenRooms}. */
    @Override public void refreshOpenRooms() { serverProxy.listOpenRooms(); }
}
