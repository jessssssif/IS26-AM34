/**
 * Server-side adapter layer between the game domain
 * ({@link it.polimi.ingsw.game.controller}) and the network: it implements
 * {@link it.polimi.ingsw.shared.match.VirtualView}, builds outgoing
 * {@code NetworkEvent}s, and routes incoming player actions to the right
 * per-room controller.
 *
 * <p>{@link it.polimi.ingsw.server.match.ServerMatchEventBroadcaster} is the
 * {@code VirtualView} implementation: one instance per room, it dispatches
 * each typed notification (color assigned, turn started, card picked, era
 * transitions, event resolutions, game ended, ...) as a
 * {@code NetworkEvent} to one player ({@code sendTo}), the whole room
 * ({@code broadcast}/{@code sendToRoom}), via
 * {@code ServerConnectionRegistry} sinks.
 *
 * <p>{@link it.polimi.ingsw.server.match.GameEventAccumulator} adapts the
 * {@link it.polimi.ingsw.game.controller.listener.EventHandler} accumulator
 * API used by the phase controllers: each {@code addEvent(key, value)} call
 * fills a working map, and {@code sendAllEvents} builds one
 * {@code NetworkEvent} from it and hands it to the broadcaster, choosing
 * per-player, per-room, or full-broadcast delivery based on the
 * {@code recipient}/{@code roomId}/{@code scope} fields present.
 *
 * <p>{@link it.polimi.ingsw.server.match.ServerControllerRouter} is the
 * single {@link it.polimi.ingsw.shared.match.ServerControllerApi} bean
 * shared by all transport handlers: it resolves the calling player's room
 * via {@code ServerRoomDirectory} and forwards each request to that room's
 * {@code GameStateController}, synchronizing on the controller instance.
 *
 * @see it.polimi.ingsw.shared.match.VirtualView
 * @see it.polimi.ingsw.game.controller.listener.EventHandler
 * @see it.polimi.ingsw.server.network
 */
package it.polimi.ingsw.server.match;
