package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.middleware.ServerProxy;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.Objects;

/**
 * Default lobby controller: a thin wrapper around {@link ServerProxy} that
 * implements the {@link ClientLobbyController} contract used by the CLI/GUI.
 * <p>
 * <p>Previously this class built {@link it.polimi.ingsw.shared.protocol.NetworkRequest}
 * envelopes inline and embedded the same {@code roomId} both in
 * {@code NetworkRequest.roomId()} and in the payload map — that duplication
 * is gone. All envelope construction now happens in
 * {@link it.polimi.ingsw.client.middleware.AbstractServerProxy}, which puts
 * each field in exactly one place.
 * <p>
 * <p>The {@link ClientLobbyModel} reference is kept because some legacy
 * call-sites still query it for nickname-based UI rendering, but it is no
 * longer used to source the nickname for outbound requests — the proxy
 * already knows it from {@code connect(...)}.
 */
public class DefaultClientLobbyController implements ClientLobbyController {

    private final ServerProxy serverProxy;
    /**
     * Held as a field for symmetry with the controller's contract.
     * Currently no method reads it back — lobby events flow through
     * {@code ClientLobbyEventApplier}, not through this controller —
     * but it remains part of the controller's identity.
     */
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
    @Override public void refreshOpenRooms() { serverProxy.listOpenRooms(); }
}
