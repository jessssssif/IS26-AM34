/**
 * Client-side in-game state machine — the counterpart to
 * {@link it.polimi.ingsw.server.match}.
 *
 * <p>{@link it.polimi.ingsw.client.match.ClientMatchModel} is the observable
 * container for everything the match UI needs: turn order, board rows,
 * offer tiles, per-player {@link it.polimi.ingsw.client.match.PlayerState}
 * (resources and collected cards), event-resolution overlays, final scores,
 * leaderboard, and the current
 * {@link it.polimi.ingsw.client.match.ClientMatchModel.InteractionState}
 * (e.g. {@code CHOOSING_COLOR}, {@code TURN_ACTION}, {@code SUSPENDED},
 * {@code GAME_ENDED}) that drives which inputs/scenes are available.
 *
 * <p>{@link it.polimi.ingsw.client.match.ClientMatchController} is the
 * UI-agnostic in-game command contract (choose color, place totem, pick
 * cards, end/skip turn, send next-round ack), implemented by
 * {@link it.polimi.ingsw.client.match.DefaultClientMatchController} by
 * forwarding to the server through the {@code ServerProxy}.
 * {@link it.polimi.ingsw.client.match.ClientMatchEventApplier} is the
 * {@link it.polimi.ingsw.shared.match.VirtualView}-shaped adapter that
 * translates inbound {@code NetworkEvent}s into mutations on
 * {@link it.polimi.ingsw.client.match.ClientMatchModel} (durable state) and
 * info/error lines via {@code InfoListener} (transient messages).
 *
 * <p>Both CLI and GUI front ends share this model/controller pair; only the
 * rendering in {@link it.polimi.ingsw.client.view} differs.
 *
 * @see it.polimi.ingsw.shared.match
 * @see it.polimi.ingsw.shared.match.view
 * @see it.polimi.ingsw.client.lobby
 */
package it.polimi.ingsw.client.match;
