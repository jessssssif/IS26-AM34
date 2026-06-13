/**
 * Shared in-game contracts: the two interfaces that define the wire-level
 * conversation between client and server for an active match.
 *
 * <p>{@link it.polimi.ingsw.shared.match.ServerControllerApi} is the
 * client&rarr;server command surface, aligned one-to-one with
 * {@code GameStateController}'s entry points (color choice, totem
 * placement, card picks, extra-turn handling, turn end, next-round ack).
 * {@link it.polimi.ingsw.server.match.ServerControllerRouter} implements it
 * on the server by routing each call to the {@code GameStateController}
 * that owns the calling player's room.
 *
 * <p>{@link it.polimi.ingsw.shared.match.VirtualView} is the
 * server&rarr;client notification contract: one method per game event
 * (preparation complete, color assigned/taken, turn notifications, card
 * picks, era transitions, event resolutions, game ended, connection-state
 * changes, ...). It is implemented on the server by
 * {@code ServerMatchEventBroadcaster}, which turns each call into a
 * {@code NetworkEvent} addressed to one player, one room, or broadcast to
 * everyone.
 *
 * <p>The DTOs passed across both interfaces live in
 * {@link it.polimi.ingsw.shared.match.view}.
 *
 * @see it.polimi.ingsw.shared.match.view
 * @see it.polimi.ingsw.server.match.ServerMatchEventBroadcaster
 */
package it.polimi.ingsw.shared.match;
