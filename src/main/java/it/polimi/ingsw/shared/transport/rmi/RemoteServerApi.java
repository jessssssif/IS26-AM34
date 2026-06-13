package it.polimi.ingsw.shared.transport.rmi;

import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * RMI entrypoint exposed by the server to clients.
 *
 * <p>The entry point the client looks up in the RMI registry and calls
 * into. Implemented by {@code RmiServerTransport}, which decodes each
 * incoming call into a {@link NetworkRequest} and forwards it to
 * {@code ServerRequestRouter} — the same dispatcher the TCP transport
 * uses (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;4.1). The mirror
 * image, for server &rarr; client pushes, is {@link RemoteClientCallback}.
 */
public interface RemoteServerApi extends Remote {

    /**
     * Registers a new RMI client connection. The server stores
     * {@code callback} so it can push {@link it.polimi.ingsw.shared.protocol.NetworkEvent}s and heartbeat
     * PINGs back to this client (see {@link RemoteClientCallback}), and
     * normalises {@code nickname} via
     * {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer} as part
     * of binding the connection (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.1).
     *
     * @param nickname the connecting player's nickname
     * @param callback the client's exported {@link RemoteClientCallback} stub
     * @throws RemoteException if the RMI call fails
     */
    void registerClient(String nickname, RemoteClientCallback callback) throws RemoteException;

    /**
     * Unregisters an RMI client connection, removing its callback and
     * heartbeat tracking. Called on graceful disconnect; ungraceful
     * disconnects are instead detected by {@link RmiHeartbeatManager}'s
     * PING/PONG timeout.
     *
     * @param nickname the disconnecting player's nickname
     * @throws RemoteException if the RMI call fails
     */
    void unregisterClient(String nickname) throws RemoteException;

    /**
     * Submits a LOBBY-scoped {@link NetworkRequest} (see
     * {@link it.polimi.ingsw.shared.protocol.Action.Scope}) for processing
     * by {@code ServerRequestRouter}. Equivalent to the TCP transport
     * reading a request envelope with {@code roomId == null}.
     *
     * @param request the request envelope; {@link NetworkRequest#roomId()} is {@code null}
     * @throws RemoteException if the RMI call fails
     */
    void submitLobbyRequest(NetworkRequest request) throws RemoteException;

    /**
     * Submits a MATCH-scoped {@link NetworkRequest} for room {@code roomId}
     * for processing by {@code ServerRequestRouter}. Equivalent to the TCP
     * transport reading a request envelope with a non-null
     * {@link NetworkRequest#roomId()}.
     *
     * @param roomId  the target room, also present on {@code request} itself
     * @param request the request envelope
     * @throws RemoteException if the RMI call fails
     */
    void submitRoomRequest(RoomId roomId, NetworkRequest request) throws RemoteException;

    /**
     * Returns the ids of all currently open (joinable) rooms. The RMI
     * equivalent of the {@code LIST_OPEN_ROOMS} action's
     * {@code "ROOM_LIST"} reply event.
     *
     * @return the open room ids, in no particular order
     * @throws RemoteException if the RMI call fails
     */
    List<String> listOpenRoomIds() throws RemoteException;

    /**
     * Client &rarr; server heartbeat PONG, sent in response to
     * {@link RemoteClientCallback#onHeartbeatRequest()}. Recorded by
     * {@link RmiHeartbeatManager#recordPong(String)} to reset this
     * client's timeout window.
     *
     * @param nickname the responding client's nickname
     * @throws RemoteException if the RMI call fails
     */
    void heartbeatPong(String nickname) throws RemoteException;

}

