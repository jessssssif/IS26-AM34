/**
 * TCP implementation of the client transport. The counterpart of
 * {@link it.polimi.ingsw.server.transport.tcp}.
 *
 * <p>{@link it.polimi.ingsw.client.transport.tcp.TcpClientTransport} opens a
 * {@link java.net.Socket} to the server, normalises the nickname via
 * {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer#normalizeNickname(String)},
 * and starts a background read loop that decodes incoming lines into
 * {@link it.polimi.ingsw.shared.protocol.NetworkResponse}s via
 * {@link it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec} and forwards
 * them to the registered
 * {@link it.polimi.ingsw.shared.protocol.ClientEventSink} (normally the
 * {@link it.polimi.ingsw.client.transport.ClientEventRouter}).
 * {@code sendLobbyRequest}/{@code sendRoomRequest} encode a
 * {@link it.polimi.ingsw.shared.protocol.NetworkRequest} and write it as a
 * single JSON line.
 *
 * <p>{@code connect} performs an explicit handshake: it sends a
 * {@code LIST_OPEN_ROOMS} request immediately after opening the socket and
 * blocks (up to a short timeout) for the server's accept/refuse verdict,
 * so this transport's {@code connect} contract mirrors the RMI transport's
 * {@code registerClient} round trip — both report success/failure
 * synchronously to {@link it.polimi.ingsw.client.middleware.VirtualServerImpl#connect}.
 * <h2>Why {@code connect} blocks for a verdict</h2>
 * A bare {@link java.net.Socket} constructor succeeds as soon as the OS
 * completes the handshake — it says nothing about whether the server
 * accepted this client at the application level (e.g. a duplicate
 * nickname). Sending {@code LIST_OPEN_ROOMS} and waiting for a reply turns
 * "the socket opened" into "the server is ready to talk to this nickname".
 * Without this, a rejected connection would surface later as a confusing
 * mid-game error instead of at the connection screen.
 *
 * @see it.polimi.ingsw.client.transport
 * @see it.polimi.ingsw.server.transport.tcp
 */
package it.polimi.ingsw.client.transport.tcp;
