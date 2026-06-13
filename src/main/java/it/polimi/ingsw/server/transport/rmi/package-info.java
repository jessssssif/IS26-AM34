/**
 * RMI implementation of the server transport.
 *
 * <p>{@link it.polimi.ingsw.server.transport.rmi.RmiServerTransport} is a
 * pure-transport class: it extends
 * {@link java.rmi.server.UnicastRemoteObject} and implements both
 * {@link it.polimi.ingsw.server.transport.ServerTransport} and
 * {@link it.polimi.ingsw.shared.transport.rmi.RemoteServerApi}. It binds
 * itself into the RMI registry under the name {@code "MesosServer"},
 * tracks each connected client's
 * {@link it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback} stub
 * keyed by nickname, runs the shared
 * {@link it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager}, and
 * forwards every decoded
 * {@link it.polimi.ingsw.shared.protocol.NetworkRequest} to
 * {@link it.polimi.ingsw.server.middleware.ServerRequestRouter} — the same
 * dispatcher the TCP transport uses. There is no RMI-specific business
 * logic beyond decoding the call and registering the connection with
 * {@link it.polimi.ingsw.server.network.ServerConnectionRegistry}.
 *
 * <p>Because the JVM embeds {@code java.rmi.server.hostname} into client
 * stubs at the moment {@code UnicastRemoteObject} exports the object,
 * {@code ServerMain} must set that system property before constructing
 * (and thus before calling {@code start(int)}) this transport.
 *
 * <p>On connection loss, this transport's heartbeat timeout callback feeds
 * into {@link it.polimi.ingsw.server.network.ConnectionLifecycleHandler#onConnectionLost},
 * exactly as the TCP close hook does — see
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1.
 *
 * @see it.polimi.ingsw.server.transport
 * @see it.polimi.ingsw.client.transport.rmi
 */
package it.polimi.ingsw.server.transport.rmi;
