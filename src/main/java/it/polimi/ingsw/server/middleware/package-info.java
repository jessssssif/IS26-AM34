/**
 * Single-source dispatch layer on the server: the shared executor and the
 * request router that both transports funnel through.
 *
 * <p>{@link it.polimi.ingsw.server.middleware.ServerRequestRouter} is the
 * one place where an action verb is mapped to a domain call and where
 * payload fields are coerced to typed values (see
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;1, pillar 2). For every
 * incoming {@link it.polimi.ingsw.shared.protocol.NetworkRequest} it: (1)
 * parses the verb against {@link it.polimi.ingsw.shared.protocol.Action#fromWire(String)},
 * rejecting unknown verbs; (2) validates required envelope/payload fields
 * via {@link it.polimi.ingsw.shared.protocol.Action#validate}, rejecting
 * malformed requests; (3) submits the dispatch to
 * {@link it.polimi.ingsw.server.middleware.ServerExecutor}; and (4)
 * dispatches to {@code LobbyService} (for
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
 * operation on one connection cannot stall the next read on another. See
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;7.1 for the full rationale and
 * &sect;7.2&ndash;7.3 for how per-room and per-lobby locking compose with
 * this shared pool.
 *
 * @see it.polimi.ingsw.shared.protocol.Action
 * @see it.polimi.ingsw.server.transport
 */
package it.polimi.ingsw.server.middleware;
