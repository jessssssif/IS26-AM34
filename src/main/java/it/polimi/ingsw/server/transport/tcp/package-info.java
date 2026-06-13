/**
 * TCP implementation of the server transport: socket accept loop,
 * line-delimited JSON read loop, and per-connection session state.
 *
 * <p>{@link it.polimi.ingsw.server.transport.tcp.TcpServerTransport} owns
 * the {@link java.net.ServerSocket} accept loop. For each accepted socket
 * it creates a {@link it.polimi.ingsw.server.transport.tcp.TcpClientSession},
 * registers it with
 * {@link it.polimi.ingsw.server.network.ServerConnectionRegistry}, and
 * starts its read loop. Once a session has decoded a line into a
 * {@link it.polimi.ingsw.shared.protocol.NetworkRequest} via
 * {@link it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec}, it is
 * forwarded — unchanged — to
 * {@link it.polimi.ingsw.server.middleware.ServerRequestRouter}. The first
 * request carrying a nickname binds that nickname to the connection
 * (case-insensitively, via
 * {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer}); later
 * requests on the same connection must match.
 *
 * <p>{@link it.polimi.ingsw.server.transport.tcp.TcpClientSession}
 * implements {@link it.polimi.ingsw.shared.protocol.ClientEventSink} so the
 * dispatcher and the broadcasters can push
 * {@link it.polimi.ingsw.shared.protocol.NetworkEvent}s back to this client
 * without knowing it is a socket. {@code pushEvent} is synchronized because
 * the game-logic thread (delivering a broadcast) and the session's own
 * heartbeat thread can both write to the output stream concurrently. The
 * session runs a PING/PONG heartbeat (interval/timeout from
 * {@code hb.ping.ms}/{@code hb.timeout.ms}, gated by
 * {@link it.polimi.ingsw.shared.transport.HeartbeatPolicy}); a PONG
 * timeout fires the session's close hook, which calls
 * {@link it.polimi.ingsw.server.network.ConnectionLifecycleHandler#onConnectionLost}
 * before the connection is removed from the registry. Any exception thrown
 * by the dispatcher while handling a request is caught, turned into an
 * {@code ERROR} event back to the client, and the read loop keeps running.
 *
 * <p>See {@code docs/NETWORK_ARCHITECTURE.md} &sect;4 for the full
 * request/response cycle over TCP and &sect;8.1 for the connection-loss
 * path.
 *
 * @see it.polimi.ingsw.server.transport
 * @see it.polimi.ingsw.client.transport.tcp
 */
package it.polimi.ingsw.server.transport.tcp;
