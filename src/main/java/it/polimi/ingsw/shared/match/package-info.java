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
 * {@code NetworkResponse} addressed to one player, one room, or broadcast to
 * everyone.
 *
 * <p>The DTOs passed across both interfaces live in
 * {@link it.polimi.ingsw.shared.match.view}.
 * <h2>Why two interfaces named after MVC roles</h2>
 * {@code ServerControllerApi} and {@code VirtualView} are named for the
 * roles they play in the client's mental model, not the server's: from the
 * client's perspective, calling {@code ServerControllerApi.pickCard(...)} is
 * indistinguishable from calling a local controller, and receiving a
 * {@code VirtualView.onCardPicked(...)} callback is indistinguishable from a
 * local view update — the network is the only difference, and it is hidden
 * behind {@link it.polimi.ingsw.client.middleware.VirtualServerImpl} and
 * {@link it.polimi.ingsw.client.transport.ClientEventRouter} respectively.
 * The one-to-one mapping to {@code GameStateController}'s entry points means
 * every new player action needs exactly one new method on
 * {@code ServerControllerApi}, one router branch, and one
 * {@code GameStateController} handler — never a parallel "is this allowed
 * over the network" decision separate from "is this allowed at all".
 *
 * <p><img src="doc-files/shared-match.svg" alt="shared.match contracts and DTOs" style="width:100%;">
 *
 * @see it.polimi.ingsw.shared.match.view
 * @see it.polimi.ingsw.server.match.ServerMatchEventBroadcaster
 */
package it.polimi.ingsw.shared.match;
