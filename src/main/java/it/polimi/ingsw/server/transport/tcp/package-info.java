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
 * <h2>Why nickname binding is lazy</h2>
 * Unlike RMI's {@code registerClient}, which carries the nickname explicitly
 * before any other call is possible, a TCP connection has no nickname until
 * the first line arrives — the socket accept itself carries no identity.
 * {@code resolveNickname} binds the session's nickname lazily, on its first
 * request, rejecting a first request with no nickname ("Nickname required on
 * first request") and rejecting a nickname already bound to another live
 * connection ("Nickname already in use"). Every subsequent request on the
 * same socket is checked against that bound nickname, so one TCP connection
 * can never silently start acting as a different player mid-session.
 *
 * @see it.polimi.ingsw.server.transport
 * @see it.polimi.ingsw.client.transport.tcp
 */
package it.polimi.ingsw.server.transport.tcp;
