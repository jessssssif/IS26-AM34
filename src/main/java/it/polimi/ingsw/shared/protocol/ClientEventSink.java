package it.polimi.ingsw.shared.protocol;

/**
 * Sink for server-side outbound events directed to one client endpoint.
 *
 * <p>Each registered {@link ConnectionId} in
 * {@code ServerConnectionRegistry} owns one implementation of this
 * interface — one per per-connection session object on the server side
 * (e.g. {@code TcpClientSession}, or the RMI counterpart that wraps a
 * {@link it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback}).
 * Every {@code *Broadcaster} (e.g. {@code ServerMatchEventBroadcaster},
 * {@code LobbyBroadcaster}) ultimately calls
 * {@link #pushEvent(NetworkEvent)} on one or more sinks resolved from the
 * registry to deliver a {@link NetworkEvent} — see
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;4.2.
 */
public interface ClientEventSink {

    /**
     * Delivers one event to this sink's client endpoint.
     *
     * <p>Implementations encode {@code event} to whatever the underlying
     * transport needs (a JSON line for TCP, a remote callback invocation
     * for RMI) and write/send it. Implementations must not block on game
     * logic.
     *
     * @param event the event to deliver
     */
    void pushEvent(NetworkEvent event);
}
