/**
 * Single-jar entry point for the MESOS application and the root of its
 * four-package architecture.
 *
 * <p>{@link it.polimi.ingsw.App} is the {@code Main-Class}: it reads the
 * first command-line argument ({@code server} or {@code client}) and
 * forwards the rest to {@code ServerMain} or {@code ClientMain}. It holds
 * no other logic — the real structure of the project lives in four
 * top-level packages:
 *
 * <ul>
 *   <li>{@code it.polimi.ingsw.game} — the MESOS board-game domain model
 *       and its phase-based controller (see {@link it.polimi.ingsw.game.controller}
 *       and {@link it.polimi.ingsw.game.model}). Pure Java: no networking,
 *       no JSON, no UI imports.</li>
 *   <li>{@code it.polimi.ingsw.shared} — wire-protocol records and view
 *       DTOs used by both client and server (see
 *       {@link it.polimi.ingsw.shared.protocol}). The only package both
 *       sides depend on.</li>
 *   <li>{@code it.polimi.ingsw.server} — the server-side network, lobby and
 *       match infrastructure (see {@link it.polimi.ingsw.server.network}).
 *       Depends on {@code game} and {@code shared}, never on {@code client}.</li>
 *   <li>{@code it.polimi.ingsw.client} — the CLI and GUI clients. Depends on
 *       {@code shared}, never on {@code game} or {@code server} — the client
 *       only ever sees DTOs and view records, never domain model classes.</li>
 * </ul>
 * <h2>Cross-cutting design choices</h2>
 * <ul>
 *   <li><b>Domain/transport decoupling.</b> {@code game} never serialises
 *       JSON or knows about sockets/RMI. It reports every state change
 *       through an {@code EventSender} accumulator
 *       ({@code addEvent}/{@code sendAllEvents}); {@code server.match}
 *       translates those flushed maps into {@code shared.protocol.NetworkResponse}s.
 *       The same domain code therefore runs identically in a standalone CLI
 *       demo, in unit tests (recording the events instead of sending them),
 *       and behind a real server.</li>
 *   <li><b>Two interchangeable transports.</b> TCP (line-delimited JSON) and
 *       RMI (Java remote interfaces) both implement the same
 *       {@code ServerTransport}/{@code ClientTransport} contracts and carry
 *       the same {@code NetworkRequest}/{@code NetworkResponse} records, so the
 *       middleware, lobby and match layers are written once and never branch
 *       on transport type.</li>
 *   <li><b>Observer everywhere.</b> The domain model (`Player`, `Dashboard`)
 *       fires listener callbacks on every mutation; the server's
 *       {@code EventSender} accumulator and the client's
 *       {@code ClientLobbyModel}/{@code ClientMatchModel} are themselves
 *       observable, so each layer re-renders in response to the layer below
 *       it changing — no layer polls another for state.</li>
 *   <li><b>Identity normalised once at the boundary.</b>
 *       {@code shared.protocol.IdentityNormalizer} canonicalises nicknames
 *       (trim + case-fold) the moment they cross from a client into the
 *       network layer, so every later comparison/lookup (room membership,
 *       turn order, reconnection) can use simple equality.</li>
 * </ul>
 * <h2>One request, end to end</h2>
 * A player's action travels: client view &rarr; client controller builds a
 * {@code NetworkRequest} &rarr; {@code ClientTransport} sends it &rarr;
 * server {@code ServerTransport} decodes it &rarr;
 * {@code ServerRequestRouter} dispatches by {@code Action} to
 * {@code LobbyControllerImpl} or {@code ServerControllerRouter} &rarr; the
 * {@code game} domain model mutates and fires listener callbacks &rarr;
 * {@code GameEventAccumulator}/{@code ServerLobbyEventBroadcaster} turn those callbacks
 * into {@code NetworkResponse}s &rarr; the server transport pushes them to one
 * or many clients &rarr; {@code ClientEventRouter} dispatches by
 * {@code eventType} to an {@code *EventApplier} &rarr; the client model
 * updates &rarr; the view re-renders.
 *
 * <p><img src="doc-files/architecture.svg" alt="Top-level package dependency overview" style="width:100%;">
 *
 * @see it.polimi.ingsw.App
 */
package it.polimi.ingsw;
