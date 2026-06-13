package it.polimi.ingsw.shared.protocol;

/**
 * Distinguishes which low-level transport a connection arrived on.
 *
 * <p>Recorded by {@code ServerConnectionRegistry} alongside each
 * {@link ConnectionId} so connection-lifecycle code (heartbeat, close
 * hooks) can branch on transport-specific behaviour where needed — for
 * example, the TCP path drives its heartbeat from
 * {@code TcpClientSession}, while the RMI path drives it from
 * {@link it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager} (see
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1). The wire format and the
 * {@link NetworkRequest}/{@link NetworkEvent} envelopes themselves are
 * identical for both values; only the framing differs.
 */
public enum TransportType {
    /** A connection over the line-delimited JSON TCP socket protocol. */
    TCP,
    /** A connection via Java RMI ({@link it.polimi.ingsw.shared.transport.rmi.RemoteServerApi}/{@link it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback}). */
    RMI
}
