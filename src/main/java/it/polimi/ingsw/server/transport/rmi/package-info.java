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
 * exactly as the TCP close hook does.
 *
 * <h2>Why the hostname must be set before construction</h2>
 * {@code UnicastRemoteObject} embeds {@code java.rmi.server.hostname} into
 * every stub at the moment an object is exported — which happens inside this
 * class's constructor, since it extends {@code UnicastRemoteObject}. Setting
 * the system property afterwards would have no effect on stubs already
 * handed out. {@code ServerMain} therefore computes the address (or applies
 * {@code --rmi-host}) and sets the property strictly before
 * {@code new RmiServerTransport(...)} — a constraint visible only by reading
 * this class's constructor, which is why it is documented here.
 *
 * @see it.polimi.ingsw.server.transport
 * @see it.polimi.ingsw.client.transport.rmi
 */
package it.polimi.ingsw.server.transport.rmi;
