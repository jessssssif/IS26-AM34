package it.polimi.ingsw.client.match;

import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.shared.match.VirtualView;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.HuntResultView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PaintingsChangeView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.SustentanceResultView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Translates inbound network events into model mutations + info
 * messages.
 *
 * <p>This adapter is the controller-side counterpart of the server's
 * broadcaster: it does not own a view. It owns:
 * <ul>
 *   <li>a {@link ClientMatchModel} — mutated; observers (CLI, JavaFX)
 *       react via the model's {@code addListener}</li>
 *   <li>an {@link InfoListener} — receives transient strings (info
 *       lines, errors) that don't belong in model state</li>
 * </ul>
 *
 * <p>This split — durable state via Observer, transient messages via
 * a separate channel — avoids polluting the model with an event log
 * while still letting every view (CLI, JavaFX, anything future) get
 * both flavours of feedback.
 *
 * <p>Three flavours of events are handled:
 * <ul>
 *   <li><b>Self-only</b> ({@code COLOR_ASSIGNED}, {@code PLACE_YOUR_TOTEM},
 *       {@code YOUR_TURN}, ...): filtered on the recipient nickname.</li>
 *   <li><b>Self-or-other</b> ({@code FOOD_CHANGED}, {@code CARD_PICKED},
 *       ...): server broadcasts to the whole room. We always update
 *       the per-nickname {@link PlayerState} so {@code show <nickname>}
 *       can answer with live data.</li>
 *   <li><b>Room-wide</b> ({@code GAME_STARTED}, {@code OFFER_TILES_AVAILABLE},
 *       ...): always processed.</li>
 * </ul>
 */
public class ClientMatchEventApplier implements VirtualView {

    private static final Logger LOGGER = Logger.getLogger(ClientMatchEventApplier.class.getName());

    private final ClientMatchModel model;
    private final InfoListener info;

    public ClientMatchEventApplier(ClientMatchModel model, InfoListener info) {
        this.model = Objects.requireNonNull(model, "model cannot be null");
        this.info = Objects.requireNonNull(info, "info cannot be null");
    }

    @Override
    public void showError(String recipientNickname, String message) {
        if (isForMe(recipientNickname)) {
            info.onError(message);
        }
    }

    @Override
    public void notifyPreparationComplete(
            int playerCount,
            List<PlayerResourceView> players,
            int upperRowSize,
            int lowerRowSize
    ) {
        PlayerResourceView me = players.stream()
                .filter(player -> model.getNickname().equals(player.nickname()))
                .findFirst()
                .orElse(null);
        if (me != null) {
            model.setFood(me.food());
            model.setPrestige(me.prestige());
        }
        model.setInteractionState(ClientMatchModel.InteractionState.CHOOSING_COLOR);
        info.onInfo("Game setup complete (" + playerCount + " players). Choose your color.");
    }

    @Override
    public void notifyColorAssigned(String recipientNickname, String colorName) {
        // Track the color in the per-player state regardless of who chose,
        // so "show <nick>" works for everyone.
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        ps.setColor(colorName);
        model.notifyPlayerStateChanged();
        if (isForMe(recipientNickname)) {
            model.setAssignedColor(colorName);
            model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
            info.onInfo("Color confirmed: " + colorName + ".");
        }
    }

    @Override
    public void notifyColorTaken(String colorName, List<String> assignedColors) {
        info.onInfo("Color " + colorName + " is no longer available.");
    }

    @Override
    public void notifyGameStarted( List<TurnOrderEntryView> turnOrder/*List<TurnOrderEntryView> turnOrder*/) {
        model.setTurnOrder(turnOrder);
        if (model.getTurnOrder().isEmpty() || model.getTurnOrder().size() != turnOrder.size()) {
            info.onInfo("Game started" );
        }
    }

    @Override
    public void notifyPlaceYourTotem(String recipientNickname, int food, int prestige) {
        model.setCurrentActor(recipientNickname);
        if (!isForMe(recipientNickname)) {
            // Another player got the prompt — I'm an observer for this
            // turn. Drop into WAITING so the CLI command filter
            // disables interaction commands ('place', 'pick') on my
            // side until the server explicitly addresses me.
            model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
            info.onInfo("It's " + recipientNickname + "'s turn to place a totem. Waiting...");
            return;
        }
        model.setFood(food);
        model.setPrestige(prestige);
        model.setInteractionState(ClientMatchModel.InteractionState.PLACE_TOTEM);
        info.onInfo("Your action: place your totem. "
                + "Type \"show tiles\" to see the available tiles, "
                + "then \"place <letterOrder>\".");
    }

    @Override
    public void notifyOfferTilesAvailable(String recipientNickname, List<OfferTileView> tiles) {
        // Broadcast — every client snapshots the placement state,
        // even though only the recipient is about to act.
        model.setAvailableOfferTiles(tiles);
    }

    @Override
    public void notifyNewRoundReady() {
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        info.onInfo("New round ready.");
    }

    @Override
    public void notifyYourTurn(String recipientNickname, int food, int prestige,
                               int picksUpper, int picksLower, String tileLabel) {
        model.setCurrentActor(recipientNickname);
        if (!isForMe(recipientNickname)) {
            // Another player got the prompt — drop into WAITING so my
            // CLI command filter disables 'pick'/'end' until I'm
            // prompted myself.
            model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
            info.onInfo("It's " + recipientNickname + "'s turn to pick. Waiting...");
            return;
        }
        model.setFood(food);
        model.setPrestige(prestige);
        model.setInteractionState(ClientMatchModel.InteractionState.TURN_ACTION);
        info.onInfo("Your action: tile " + tileLabel + " gives you "
                + picksUpper + " pick(s) from upper and "
                + picksLower + " pick(s) from lower. "
                + "Use \"pick upper <position>\" or \"pick lower <position>\". "
                + "Note: event cards are never pickable. The turn ends "
                + "automatically when no mandatory picks remain; type \"end\" "
                + "only if you want to skip optional building purchases.");
    }

    @Override
    public void notifyAllTotemsPlaced() {
        // Phase 1 is over. Drop into WAITING so the CLI command filter
        // disables "place" until the per-player YOUR_TURN prompt
        // arrives — without this, the user could still type "place N"
        // for the brief window between this event and the first
        // YOUR_TURN, and would get a confusing "not your turn" error
        // from the server.
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        info.onInfo("All totems have been placed.");
    }

    @Override
    public void notifyTotemPlaced(String nickname, int tileIndex) {
        // Mark the tile as occupied in the local snapshot so the next render
        // shows it taken. The server doesn't re-broadcast OFFER_TILES_AVAILABLE
        // until the next placement turn, so we update locally instead.
        PlayerState ps = model.getPlayerState(nickname);
        String color = ps != null ? ps.getColor() : null;
        List<OfferTileView> updated = new ArrayList<>();
        for (OfferTileView t : model.getAvailableOfferTiles()) {
            if (t.letterOrder() == tileIndex) {
                updated.add(new OfferTileView(
                        t.letterOrder(), t.letterLabel(),
                        false, color,
                        t.picksFromUpper(), t.picksFromLower(), t.foodAction()));
            } else {
                updated.add(t);
            }
        }
        model.setAvailableOfferTiles(updated);

        if (isForMe(nickname)) {
            // I just placed my totem successfully. Drop into WAITING so the
            // CLI command filter disables "place" while remaining players
            // take their turns. Without this, the user could re-issue
            // "place N" between TOTEM_PLACED and either PLACE_YOUR_TOTEM
            // (for the next player) or ALL_TOTEMS_PLACED — the server then
            // rejects with "Not your turn to place".
            model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        }
        info.onInfo(nickname + " placed totem on tile " + tileIndex + ".");
    }

    @Override
    public void notifyTotemReturned(String nickname, int positionInOrderTile, int foodBonus) {
        int position = positionInOrderTile + 1;
        if (foodBonus > 0) {
            info.onInfo(nickname + " returned to turn order position " + position
                    + " and gained +" + foodBonus + " food.");
            return;
        }
        if (foodBonus < 0) {
            info.onInfo(nickname + " returned to turn order position " + position
                    + " and paid 1 food (last-position penalty).");
            return;
        }
        info.onInfo(nickname + " returned to turn order position " + position
                + " (no food bonus).");
    }

    @Override
    public void notifyLastPositionPenalty(String nickname, int prestige) {
        info.onInfo(nickname + " resolved last-position penalty (prestige now: " + prestige + ").");
    }

    @Override
    public void notifyCardRemovedFromUpper(String cardType) {
        // Apply the delta to the visible display so the user sees the
        // card disappear immediately, without waiting for the next
        // BOARD_ROWS_UPDATED snapshot. Pickability is refreshed via
        // a separate PICKABLE_UPDATED.
        model.removeFromUpperDisplay(cardType);
        info.onInfo("Upper row no longer holds: " + cardType + ".");
    }

    @Override
    public void notifyCardRemovedFromLower(String cardType) {
        model.removeFromLowerDisplay(cardType);
        info.onInfo("Lower row no longer holds: " + cardType + ".");
    }

    @Override
    public void notifyUpperMovedToLower(int movedCount) {
        info.onInfo("Moved " + movedCount + " cards from upper to lower row.");
    }

    @Override
    public void notifyLowerDiscarded(int discardedCount) {
        info.onInfo("Discarded " + discardedCount + " cards from lower row.");
    }

    @Override
    public void notifyUpperRefilled(int cardCount) {
        info.onInfo("Upper row refilled with " + cardCount + " cards.");
    }

    @Override
    public void notifyLowerRefilled(int cardCount) {
        info.onInfo("Lower row refilled with " + cardCount + " cards.");
    }

    @Override
    public void notifyPickableUpdated(List<CardView> upperPickable, List<CardView> lowerPickable) {
        model.setPickableCards(upperPickable, lowerPickable);
        // If the player still has building purchases available but no
        // mandatory characters left, the server has not auto-ended the
        // turn. Suggest "end" so they can skip optional buys.
        // (When all mandatory picks are consumed, the server auto-ends
        // anyway and TURN_ACTION transitions to WAITING — no hint
        // needed.)
        if (model.getInteractionState() == ClientMatchModel.InteractionState.TURN_ACTION
                && upperPickable.isEmpty() && lowerPickable.isEmpty()) {
            info.onInfo("No more picks available. Type \"end\" to pass the turn.");
        }
    }

    @Override
    public void notifyBoardRowsUpdated(List<CardView> upperRow, List<CardView> lowerRow) {
        // Full visible board snapshot — events and unaffordable
        // buildings included. Use {@link #notifyPickableUpdated} for
        // the filtered subset the player is allowed to pick.
        // FINE level: this fires on every model refresh (multiple times
        // per turn) and would otherwise interleave with the user-facing
        // CLI output. Visible only when the developer raises the JUL
        // level explicitly.
        LOGGER.fine(() -> "[Client] BOARD_ROWS_UPDATED received: upper="
                + (upperRow == null ? "null" : upperRow.size())
                + " lower=" + (lowerRow == null ? "null" : lowerRow.size()));
        model.setBoardDisplay(upperRow, lowerRow);
    }

    @Override
    public void notifyCardPicked(String recipientNickname, String cardType, CardView card,
                                 int food, int prestige) {
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        ps.setFood(food);
        ps.setPrestige(prestige);
        model.notifyPlayerStateChanged();
        String detail = card == null ? cardType : card.prettyFormat();
        if (isForMe(recipientNickname)) {
            model.setFood(food);
            model.setPrestige(prestige);
            info.onInfo("You picked: " + detail + ".");
            // Every pick removes a card from its row, so the numbering
            // the player just saw via {@code show upper}/{@code show lower}
            // is now off-by-one for every position past the picked card.
            // Remind them to refresh before the next pick. Slightly
            // noisy on the LAST pick of the turn (the turn auto-ends
            // anyway and TURN_ACTION transitions to WAITING — no hint
            // needed) but harmless; the alternative is to wait until
            // we know whether the turn continues, which requires
            // ordering the hint after PICKABLE_REFRESH and is fragile.
            if (model.getInteractionState() == ClientMatchModel.InteractionState.TURN_ACTION
                    || model.getInteractionState() == ClientMatchModel.InteractionState.EXTRA_TURN_ACTION) {
                info.onInfo("Tip: row positions shifted — run 'show upper'/'show lower' "
                        + "to see the updated numbering before your next pick.");
            }
        } else {
            info.onInfo(recipientNickname + " picked: " + detail + ".");
        }
    }

    @Override
    public void notifyCharacterAdded(String recipientNickname, String characterType, CardView card,
                                     int food) {
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        ps.setFood(food);
        ps.addCollectedCard(card);
        model.notifyPlayerStateChanged();
        String detail = card == null ? characterType : card.prettyFormat();
        if (isForMe(recipientNickname)) {
            model.setFood(food);
            info.onInfo("You added a character to your tribe: " + detail + ".");
        } else {
            info.onInfo(recipientNickname + " added a character: " + detail + ".");
        }
    }

    @Override
    public void notifyBuildingAdded(String recipientNickname, String buildingName, CardView card,
                                    int costPaid, int food) {
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        ps.setFood(food);
        ps.addCollectedCard(card);
        model.notifyPlayerStateChanged();
        String detail = card == null ? buildingName : card.prettyFormat();
        if (isForMe(recipientNickname)) {
            model.setFood(food);
            info.onInfo("You added a building to your tribe: " + detail
                    + " (cost paid: " + costPaid + ").");
        } else {
            info.onInfo(recipientNickname + " added a building: " + detail
                    + " (cost paid: " + costPaid + ").");
        }
    }

    @Override
    public void notifyFoodChanged(String recipientNickname, int food) {
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        // Compute the delta BEFORE we mutate the model so the local
        // player gets a clear "+X food / -Y food" line. We only print
        // for the local player — broadcasting a line for every other
        // player's food change would be too noisy during event
        // resolution (Hunt, Sustentance, Paintings…).
        boolean forMe = isForMe(recipientNickname);
        int delta = forMe ? (food - model.getFood()) : 0;
        ps.setFood(food);
        model.notifyPlayerStateChanged();
        if (forMe) {
            model.setFood(food);
            if (delta > 0) {
                info.onInfo("You gained +" + delta + " food (now " + food + ").");
            } else if (delta < 0) {
                info.onInfo("You lost " + (-delta) + " food (now " + food + ").");
            }
            // delta == 0 → silent (idempotent / no actual change)
        }
        // refresh a food for Turn order
        model.refreshTurnOrderFood();

    }

    @Override
    public void notifyPrestigeChanged(String recipientNickname, int prestige) {
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        ps.setPrestige(prestige);
        model.notifyPlayerStateChanged();
        if (isForMe(recipientNickname)) {
            model.setPrestige(prestige);
        }
    }

    @Override
    public void notifyNewEra(String eraName, List<String> newBuildings,
                             List<String> discardedBuildings, List<String> movedToLower) {
        info.onInfo("New era started: " + eraName + ".");
        // Era transitions reshuffle the building rows. Tell the player
        // what just happened so they can plan their next picks.
        if (movedToLower != null && !movedToLower.isEmpty()) {
            info.onInfo("  Buildings moved to lower row (now at discount): "
                    + String.join(", ", movedToLower) + ".");
        }
        if (discardedBuildings != null && !discardedBuildings.isEmpty()) {
            info.onInfo("  Buildings discarded (no longer available): "
                    + String.join(", ", discardedBuildings) + ".");
        }
        if (newBuildings != null && !newBuildings.isEmpty()) {
            info.onInfo("  New buildings revealed on upper row: "
                    + String.join(", ", newBuildings) + ".");
        }
    }

    @Override
    public void notifyHuntResolved(List<HuntResultView> results) {
        if (results == null || results.isEmpty()) return;
        info.onInfo("Hunt resolved:");
        for (HuntResultView r : results) {
            info.onInfo("  " + r.nickname()
                    + " gained " + r.food() + " food and " + r.prestige() + " prestige.");
        }
        // Refresh own resources if the recipient is me. The
        // food/prestige updates have already been applied server-side
        // and broadcast as separate FOOD_CHANGED / PRESTIGE_CHANGED
        // events to each affected player; here we only narrate the
        // round-end summary.
    }

    @Override
    public void notifyRitualResolved(List<String> winners, List<String> losers,
                                     int gainPrestige, int losePrestige) {
        info.onInfo("Ritual resolved:");
        if (winners != null && !winners.isEmpty()) {
            info.onInfo("  Winners (most stars, +" + gainPrestige + " PP): "
                    + String.join(", ", winners));
        }
        if (losers != null && !losers.isEmpty()) {
            info.onInfo("  Losers (fewest stars, -" + losePrestige + " PP, unless shielded): "
                    + String.join(", ", losers));
        }
    }

    @Override
    public void notifyPaintingsResolved(List<PaintingsChangeView> changes) {
        if (changes == null || changes.isEmpty()) return;
        info.onInfo("Paintings resolved:");
        for (PaintingsChangeView c : changes) {
            int d = c.prestigeDelta();
            String sign = d >= 0 ? "+" : "";
            info.onInfo("  " + c.nickname() + ": " + sign + d + " prestige.");
        }
    }

    @Override
    public void notifySustentanceResolved(List<SustentanceResultView> results) {
        if (results == null || results.isEmpty()) return;
        info.onInfo("Sustentance resolved:");
        for (SustentanceResultView r : results) {
            info.onInfo("  " + r.nickname()
                    + " paid " + r.foodPaid() + " food, lost "
                    + r.prestigeLost() + " prestige.");
        }
    }
    @Override
    public void notifyGameEnded(List<EndGameScoreView> scores) {
        model.setFinalScores(scores);
        model.setInteractionState(ClientMatchModel.InteractionState.GAME_ENDED);
        info.onInfo("Game ended.");
    }

    @Override
    public void notifyPlayerDisconnected(String nickname) {
        model.addDisconnectedPlayer(nickname);
        info.onInfo("Player " + nickname + " disconnected.");
    }

    @Override
    public void notifyPlayerReconnected(String nickname) {
        model.removeDisconnectedPlayer(nickname);
        info.onInfo("Player " + nickname + " reconnected.");
    }

    @Override
    public void notifyMatchTerminated(String reason) {
        model.setInteractionState(ClientMatchModel.InteractionState.GAME_ENDED);
        info.onInfo("Match terminated: " + reason);
    }

    @Override
    public void notifyMatchSuspended() {
        model.setInteractionState(ClientMatchModel.InteractionState.SUSPENDED);
        info.onInfo("Match suspended: waiting for more players to reconnect...");
    }

    @Override
    public void notifyMatchResumed() {
        // Upon resumption, the next event (e.g. YOUR_TURN) will correctly
        // transition the interaction state. We drop into WAITING for now.
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        info.onInfo("Match resumed.");
    }

    @Override
    public void notifyExtraTurnAction(String recipientNickname) {
        model.setCurrentActor(recipientNickname);
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setInteractionState(ClientMatchModel.InteractionState.EXTRA_TURN_ACTION);
        info.onInfo("Extra turn action: pick 1 card from upper row or skip.");
    }

    @Override
    public void notifyExtraTurnSkipped(String recipientNickname) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        info.onInfo("Extra turn skipped.");
    }

    @Override
    public void notifyTurnEnded(String recipientNickname) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        info.onInfo("Turn ended. Waiting for the next action.");
    }

    public void notifyLeaderboard(int playerCount, List<LeaderboardEntryView> entries,
                                  Map<String, Integer> myPositions) {
        // Each player gets the full leaderboard for their playerCount;
        // the server also sends a name→rank map so each client can show
        // its own position without scanning the list. A nickname may
        // appear multiple times in the historical ranking, so the rank
        // here is the one for the just-finished game's row.
        int myPosition = 0;
        if (myPositions != null) {
            Integer mine = myPositions.get(model.getNickname());
            if (mine != null) myPosition = mine;
        }
        model.setLeaderboard(playerCount, entries, myPosition);
    }

    private boolean isForMe(String recipientNickname) {
        return recipientNickname == null || model.getNickname().equals(recipientNickname);
    }
}