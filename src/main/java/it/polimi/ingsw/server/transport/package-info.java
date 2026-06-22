/**
 * The top-level server-side transport abstraction implemented by the TCP
 * and RMI transports under {@link it.polimi.ingsw.server.transport.tcp} and
 * {@link it.polimi.ingsw.server.transport.rmi}.
 *
 * <p>{@link it.polimi.ingsw.server.transport.ServerTransport} is the
 * contract every transport implements: lifecycle ({@code start}/
 * {@code stop}), connection registration
 * ({@code registerClient}/{@code unregisterClient}), and the two request
 * entry points {@code handleLobbyRequest} and
 * {@code handleRoomRequest(roomId, request)}. The interface is
 * deliberately transport-agnostic — nothing here knows about sockets or
 * RMI registries.
 *
 * <p>Both {@code TcpServerTransport} and {@code RmiServerTransport} are
 * thin: once a transport has decoded an incoming call into a
 * {@link it.polimi.ingsw.shared.protocol.NetworkRequest}, it delegates to
 * the same {@link it.polimi.ingsw.server.middleware.ServerRequestRouter}.
 * There is no transport-specific business logic — only I/O, decoding, and
 * registration with {@link it.polimi.ingsw.server.network.ServerConnectionRegistry}.
 *
 * <p>Adding a new transport means implementing this interface, decoding
 * incoming bytes into a {@code NetworkRequest}, calling
 * {@code dispatcher.submitAsync(nickname, MyTransportType, request, errorSink)},
 * and registering a {@link it.polimi.ingsw.shared.protocol.ClientEventSink}
 * with the connection registry for outbound
 * {@link it.polimi.ingsw.shared.protocol.NetworkResponse}s. No domain code
 * changes, no additional thread pool, no new switch statement.
 * <h2>Why transports don't expose "send"</h2>
 * {@code ServerTransport} has no {@code sendEvent} method. Outbound
 * {@code NetworkResponse}s are pushed via the
 * {@link it.polimi.ingsw.shared.protocol.ClientEventSink} each transport
 * registers per connection in {@code ServerConnectionRegistry} — so anything
 * that wants to notify a client ({@code ServerMatchEventBroadcaster},
 * {@code ServerLobbyEventBroadcaster}) depends only on the registry, never on which
 * transport a client is using. This is what lets one room mix a TCP player
 * and an RMI player transparently: the broadcaster sends to both sinks
 * identically.
 *
 * <p><img src="doc-files/transport.svg" alt="server.transport TCP and RMI implementations" style="width:100%;">
 *
 * @see it.polimi.ingsw.server.transport.tcp
 * @see it.polimi.ingsw.server.transport.rmi
 * @see it.polimi.ingsw.server.middleware.ServerRequestRouter
 */
package it.polimi.ingsw.server.transport;
