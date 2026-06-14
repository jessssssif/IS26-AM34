/**
 * RMI implementation of the client transport. The counterpart of
 * {@link it.polimi.ingsw.server.transport.rmi}.
 *
 * <p>{@link it.polimi.ingsw.client.transport.rmi.RmiClientTransport} extends
 * {@link java.rmi.server.UnicastRemoteObject} and implements both
 * {@link it.polimi.ingsw.client.transport.ClientTransport} and
 * {@link it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback}. On
 * {@code connect}, it looks up
 * {@link it.polimi.ingsw.shared.transport.rmi.RemoteServerApi} in the RMI
 * registry, normalises the nickname via
 * {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer#normalizeNickname(String)},
 * and registers itself as the server's callback target — so the server
 * receives a stub of this object and can push
 * {@link it.polimi.ingsw.shared.protocol.NetworkEvent}s via
 * {@code onServerEvent}, which this transport forwards to whatever
 * {@link it.polimi.ingsw.shared.protocol.ClientEventSink} was set via
 * {@code setEventSink} (normally the
 * {@link it.polimi.ingsw.client.transport.ClientEventRouter}).
 *
 * <p>This transport also answers {@code onHeartbeatRequest} PINGs from the
 * server's {@link it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager}
 * and runs its own watchdog: if no PING arrives within {@code hb.timeout.ms}
 * (read from {@code config.properties}, gated by
 * {@link it.polimi.ingsw.shared.transport.HeartbeatPolicy}), it declares the
 * connection dead and disconnects locally. If RMI callbacks fail to reach
 * the client (e.g. behind NAT or with multiple network interfaces), set
 * {@code -Djava.rmi.server.hostname=<client-IP>} on the client JVM.
 *
 * <h2>Why the client is itself a remote object</h2>
 * Unlike the TCP transport, where the server pushes events down the same
 * socket the client opened, an RMI stub is callable only by whoever looked it
 * up — the client can call {@code RemoteServerApi}, but the server cannot
 * call the client back unless the client is also a remote object. Hence
 * {@code RmiClientTransport extends UnicastRemoteObject implements
 * RemoteClientCallback}, exported once at {@code connect} and handed to the
 * server as a stub during {@code registerClient}. The watchdog in this class
 * is the client-side mirror of
 * {@link it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager}: each side
 * independently notices when the other stops responding, using the same
 * {@code config.properties} timeouts.
 *
 * @see it.polimi.ingsw.client.transport
 * @see it.polimi.ingsw.server.transport.rmi
 */
package it.polimi.ingsw.client.transport.rmi;
