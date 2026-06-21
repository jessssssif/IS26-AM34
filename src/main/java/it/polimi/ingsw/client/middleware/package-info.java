/**
 * Client-side middleware: the layer between the views and the wire. The
 * client-side counterpart of {@link it.polimi.ingsw.server.middleware}.
 *
 * <p>{@link it.polimi.ingsw.client.middleware.VirtualServerImpl} is the
 * single concrete implementation of
 * {@link it.polimi.ingsw.shared.protocol.VirtualServer}. It is the only place
 * client-side code constructs a
 * {@link it.polimi.ingsw.shared.protocol.NetworkRequest} envelope: every
 * method builds the envelope using an
 * {@link it.polimi.ingsw.shared.protocol.Action} constant for the verb
 * (never a raw string, so typos fail to compile) and the proxy's own
 * normalised nickname, then delegates the actual send to whichever
 * {@link it.polimi.ingsw.client.transport.ClientTransport} was injected at
 * construction time. The nickname is normalised once, at
 * {@link it.polimi.ingsw.client.middleware.VirtualServerImpl#connect}, via
 * {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer#normalizeNickname(String)} —
 * so what travels on the wire is already canonical.
 *
 * <p>{@code VirtualServer} is the <em>client-side</em> facade for outbound
 * calls (the client talking to the server, per the {@code *Proxy} naming
 * convention). Controllers call its
 * typed methods (e.g. {@code pickCard(roomId, fromUpperRow, position)});
 * they never build an envelope by hand and never see a transport. The "no
 * payload duplicates" rule — identity fields live only on the envelope —
 * is enforced by construction here: every {@code Map.of(...)} payload this
 * class builds carries action-specific data only.
 *
 * <p>Adding a new transport requires no change to this package: implement
 * {@link it.polimi.ingsw.client.transport.ClientTransport} for the new
 * protocol and pass an instance of it to
 * {@code new VirtualServerImpl(transport)} from the bootstrap.
 * <h2>Why normalisation happens once, here</h2>
 * {@code connect} is the only place the client ever calls
 * {@code IdentityNormalizer#normalizeNickname}; every later
 * {@code VirtualServerImpl} method reuses the already-normalised nickname
 * stored at construction. This mirrors the server side, where normalisation
 * happens once at the network boundary — by normalising on both ends exactly
 * once, every later comparison (room membership, turn order, reconnection
 * matching) can use plain {@code equals} without either side re-deriving the
 * canonical form.
 *
 * @see it.polimi.ingsw.shared.protocol.VirtualServer
 * @see it.polimi.ingsw.client.transport
 * @see it.polimi.ingsw.server.middleware
 */
package it.polimi.ingsw.client.middleware;
