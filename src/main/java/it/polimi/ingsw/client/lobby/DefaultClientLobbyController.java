package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.middleware.ServerProxy;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.Objects;

/**
 * Default lobby controller: a thin wrapper around {@link ServerProxy}
 * that implements the {@link ClientLobbyController} contract used by
 * the CLI/GUI. Envelope construction is centralised in
 * {@link it.polimi.ingsw.client.middleware.AbstractServerProxy}; this
 * controller only translates intent ({@code createRoom},
 * {@code joinRoom}, ...) into the matching proxy call.
 *
 * <p>The {@link ClientLobbyModel} reference is held but not consumed
 * by any method here — incoming events update the model through
 * {@link ClientLobbyEventApplier}, not through this controller. The
 * field is kept as part of the controller's identity (and to make a
 * future GUI's dependency injection consistent across controllers).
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
    @Override public void reconnect(RoomId roomId) { serverProxy.reconnect(roomId); }
    @Override public void refreshOpenRooms() { serverProxy.listOpenRooms(); }
}
