package it.polimi.ingsw.shared.transport.rmi;

import it.polimi.ingsw.shared.protocol.NetworkEvent;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * RMI callback exposed by the client for server push events.
 *
 * <p>The client exports an instance of this interface (see
 * {@code RmiClientTransport}) and hands the stub to the server during
 * {@code registerClient} on {@link RemoteServerApi}. The server then holds
 * one callback per registered client and uses it to push
 * {@link NetworkEvent}s and heartbeat PINGs — the mirror image of
 * {@link RemoteServerApi}. See {@code docs/NETWORK_ARCHITECTURE.md} &sect;4.2.
 */
public interface RemoteClientCallback extends Remote {

    /**
     * Delivers one {@link NetworkEvent} to this client. Called by the
     * server's {@code *Broadcaster}s via the
     * {@link it.polimi.ingsw.shared.protocol.ClientEventSink} resolved for
     * this connection.
     *
     * @param event the event to deliver
     * @throws RemoteException if the RMI call fails (e.g. the client is unreachable)
     */
    void onServerEvent(NetworkEvent event) throws RemoteException;

    /**
     * Server &rarr; client heartbeat PING, issued periodically by
     * {@link RmiHeartbeatManager}. The client is expected to reply via
     * {@link RemoteServerApi#heartbeatPong(String)}. A
     * {@link RemoteException} on this call (or a missing PONG within the
     * configured timeout) is treated as a connection loss — see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1.
     *
     * @throws RemoteException if the RMI call fails (e.g. the client is unreachable)
     */
    void onHeartbeatRequest() throws RemoteException;
}

