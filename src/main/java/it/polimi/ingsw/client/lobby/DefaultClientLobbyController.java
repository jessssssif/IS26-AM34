package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.protocol.VirtualServer;
import it.polimi.ingsw.shared.protocol.RoomId;
import java.util.Objects;

/**
 * Default lobby controller: thin wrapper over {@link VirtualServer}.
 * Translates {@code createRoom} / {@code joinRoom} / ... into proxy
 * calls; envelope construction lives in the proxy. Incoming events
 * are applied by {@link ClientLobbyEventApplier}, not here.
 */
public class DefaultClientLobbyController implements ClientLobbyController {

    private final VirtualServer virtualServer;
    /** Held for contract symmetry; not consumed by any method here. */
    @SuppressWarnings({"unused", "FieldCanBeLocal"})
    private final ClientLobbyModel lobbyModel;

    /**
     * @param virtualServer the proxy used to forward every command to the server
     * @param lobbyModel  the lobby model for this session (kept for contract
     *                     symmetry with other controllers; not read here —
     *                     state updates flow through {@link ClientLobbyEventApplier})
     */
    public DefaultClientLobbyController(VirtualServer virtualServer, ClientLobbyModel lobbyModel) {
        this.virtualServer = Objects.requireNonNull(virtualServer, "virtualServer");
        this.lobbyModel = Objects.requireNonNull(lobbyModel, "lobbyModel");
    }

    /**
     * Forwards to {@code virtualServer.createRoom}. Always returns
     * {@code null}: the real {@link RoomId} arrives asynchronously via a
     * {@code ROOM_CREATED} event, applied to {@link ClientLobbyModel} by
     * {@link ClientLobbyEventApplier}.
     */
    @Override
    public RoomId createRoom(int targetPlayers) {
        virtualServer.createRoom(targetPlayers);
        // The real RoomId arrives asynchronously via ROOM_CREATED event.
        return null;
    }

    /** Forwards to {@code virtualServer.joinRoom}. */
    @Override public void joinRoom(RoomId roomId) { virtualServer.joinRoom(roomId); }
    /** Forwards to {@code virtualServer.leaveRoom}. */
    @Override public void leaveRoom(RoomId roomId) { virtualServer.leaveRoom(roomId); }
    /** Forwards to {@code virtualServer.markReady}. */
    @Override public void setReady(RoomId roomId, boolean ready) { virtualServer.markReady(roomId, ready); }
    /** Forwards to {@code virtualServer.startRoom}. */
    @Override public void startRoom(RoomId roomId) { virtualServer.startRoom(roomId); }
    /** Forwards to {@code virtualServer.reconnect}. */
    @Override public void reconnect(RoomId roomId) { virtualServer.reconnect(roomId); }
    /** Forwards to {@code virtualServer.listOpenRooms}. */
    @Override public void refreshOpenRooms() { virtualServer.listOpenRooms(); }
}
