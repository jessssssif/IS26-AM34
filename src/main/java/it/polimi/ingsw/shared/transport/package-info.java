/**
 * Wire-format and connection-health definitions shared by both the TCP and
 * RMI transports, on both the client and the server side.
 *
 * <p>{@link it.polimi.ingsw.shared.transport.HeartbeatPolicy} is a single
 * on/off switch for the PING/PONG health-check machinery, driven by the
 * {@code hb.enabled} property in {@code config.properties} (default
 * {@code true}) and cached at class-load time. Both heartbeat
 * implementations — {@link it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager}
 * on the RMI side and the per-session heartbeat in
 * {@link it.polimi.ingsw.server.transport.tcp.TcpClientSession} on the TCP
 * side — consult this policy before scheduling any PING traffic, so the
 * heartbeat can be disabled uniformly (e.g. while debugging under a
 * breakpoint) without touching transport-specific code.
 *
 * <p>The two subpackages hold the actual wire-format codecs and remote
 * interfaces:
 * <ul>
 *   <li>{@link it.polimi.ingsw.shared.transport.tcp} — the JSON line codec
 *       shared by {@link it.polimi.ingsw.server.transport.tcp.TcpServerTransport}
 *       and {@link it.polimi.ingsw.client.transport.tcp.TcpClientTransport};</li>
 *   <li>{@link it.polimi.ingsw.shared.transport.rmi} — the RMI remote
 *       interfaces shared between the client stub and the server skeleton,
 *       plus the server-side heartbeat scheduler.</li>
 * </ul>
 *
 * <p>Everything here is consumed identically regardless of which side of
 * the connection it runs on: the same
 * {@link it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec} encodes and
 * decodes both {@link it.polimi.ingsw.shared.protocol.NetworkRequest} and
 * {@link it.polimi.ingsw.shared.protocol.NetworkEvent}, and the same
 * {@link it.polimi.ingsw.shared.transport.rmi.RemoteServerApi} /
 * {@link it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback} pair of
 * interfaces is implemented by the server transport and the client
 * transport respectively. See {@code docs/NETWORK_ARCHITECTURE.md} &sect;5
 * for the envelope shapes and &sect;8.1 for how the heartbeat feeds into
 * connection-loss handling.
 *
 * @see it.polimi.ingsw.shared.protocol
 */
package it.polimi.ingsw.shared.transport;
