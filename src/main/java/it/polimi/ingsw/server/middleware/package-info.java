/**
 * Single-source dispatch layer on the server: the shared executor and the
 * request router that both transports funnel through.
 *
 * <p>{@link it.polimi.ingsw.server.middleware.ServerRequestRouter} is the
 * one place where an action verb is mapped to a domain call and where
 * payload fields are coerced to typed values. For every
 * incoming {@link it.polimi.ingsw.shared.protocol.NetworkRequest} it: (1)
 * parses the verb against {@link it.polimi.ingsw.shared.protocol.Action#fromWire(String)},
 * rejecting unknown verbs; (2) validates required envelope/payload fields
 * via {@link it.polimi.ingsw.shared.protocol.Action#validate}, rejecting
 * malformed requests; (3) submits the dispatch to
 * {@link it.polimi.ingsw.server.middleware.ServerExecutor}; and (4)
 * dispatches to {@code LobbyController} (for
 * {@link it.polimi.ingsw.shared.protocol.Action.Scope#LOBBY} verbs) or
 * {@code ServerControllerApi} (for
 * {@link it.polimi.ingsw.shared.protocol.Action.Scope#MATCH} verbs).
 * Game-rule legality — whether a move is legal given the current phase — is
 * left to the phase controllers underneath; this router only enforces
 * protocol-level correctness.
 *
 * <p>{@link it.polimi.ingsw.server.middleware.ServerExecutor} wraps a single
 * fixed daemon thread pool (default 20 workers, configurable via
 * {@code executor.workers}). Both the TCP and RMI transports submit
 * dispatch work to this one pool via
 * {@link it.polimi.ingsw.server.middleware.ServerRequestRouter#submitAsync},
 * which guarantees the two transports share the same back-pressure
 * characteristics and lets the worker count be tuned from a single place.
 * Crucially, this keeps the TCP read loop in
 * {@code TcpClientSession} from ever blocking on game logic: a slow lobby
 * operation on one connection cannot stall the next read on another.
 * <h2>Two layers of "no"</h2>
 * {@code ServerRequestRouter}'s validation and the phase controllers'
 * legality checks reject requests for different audiences. A request that
 * fails {@code Action.fromWire}/{@code Action.validate} (unknown verb,
 * missing {@code roomId}, missing payload field) indicates a client bug — the
 * envelope itself is malformed, independent of game state — and is rejected
 * uniformly here, the same way for every {@code Action}. A request that is
 * well-formed but illegal right now (not this player's turn, can't afford
 * this card — see
 * {@link it.polimi.ingsw.game.utility.exceptions.CardPickException}) is a
 * normal part of gameplay, decided by the phase controller that actually
 * knows the current state, and reported back as a {@code Reason}-carrying
 * {@code ERROR} rather than a router-level rejection.
 *
 * <p><img src="doc-files/dispatch.svg" alt="server.middleware dispatch chain" style="width:100%;">
 *
 * @see it.polimi.ingsw.shared.protocol.Action
 * @see it.polimi.ingsw.server.transport
 */
package it.polimi.ingsw.server.middleware;
