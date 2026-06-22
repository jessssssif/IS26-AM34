/**
 * Server-side adapter layer between the game domain
 * ({@link it.polimi.ingsw.game.controller}) and the network: it implements
 * {@link it.polimi.ingsw.shared.match.VirtualView}, builds outgoing
 * {@code NetworkResponse}s, and routes incoming player actions to the right
 * per-room controller.
 *
 * <p>{@link it.polimi.ingsw.server.match.ServerMatchEventBroadcaster} is the
 * {@code VirtualView} implementation: one instance per room, it dispatches
 * each typed notification (color assigned, turn started, card picked, era
 * transitions, event resolutions, game ended, ...) as a
 * {@code NetworkResponse} to one player ({@code sendTo}), the whole room
 * ({@code broadcast}/{@code sendToRoom}), via
 * {@code ServerConnectionRegistry} sinks.
 *
 * <p>{@link it.polimi.ingsw.server.match.GameEventAccumulator} adapts the
 * {@link it.polimi.ingsw.game.controller.listener.EventSender} accumulator
 * API used by the phase controllers: each {@code addEvent(key, value)} call
 * fills a working map, and {@code sendAllEvents} builds one
 * {@code NetworkResponse} from it and hands it to the broadcaster, choosing
 * per-player, per-room, or full-broadcast delivery based on the
 * {@code recipient}/{@code roomId}/{@code scope} fields present.
 *
 * <p>{@link it.polimi.ingsw.server.match.ServerControllerRouter} is the
 * single {@link it.polimi.ingsw.shared.match.ServerControllerApi} bean
 * shared by all transport handlers: it resolves the calling player's room
 * via {@code ServerRoomDirectory} and forwards each request to that room's
 * {@code GameStateController}, synchronizing on the controller instance.
 * <h2>Why the router synchronizes on the controller</h2>
 * {@code GameStateController} and the phase controllers it owns are written
 * as single-threaded game logic — no internal locking — because the
 * rulebook state machine is inherently sequential (one player's turn at a
 * time). {@code ServerRequestRouter}/{@code ServerExecutor} dispatch from a
 * shared thread pool, so {@code ServerControllerRouter} is the one place
 * that re-imposes single-threaded access: every {@code handleXxx} method
 * {@code synchronized}s on the resolved {@code GameStateController} instance
 * before calling into it. Two requests for the same room therefore queue
 * behind each other, while requests for different rooms run fully in
 * parallel — the lock granularity is "one game at a time", not "one server at
 * a time".
 *
 * <p><img src="doc-files/match.svg" alt="server.match event routing and command dispatch" style="width:100%;">
 *
 * @see it.polimi.ingsw.shared.match.VirtualView
 * @see it.polimi.ingsw.game.controller.listener.EventSender
 * @see it.polimi.ingsw.server.network
 */
package it.polimi.ingsw.server.match;
