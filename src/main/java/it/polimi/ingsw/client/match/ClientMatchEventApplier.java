package it.polimi.ingsw.client.match;

import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.shared.match.VirtualView;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.HuntResultView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.PlayerSnapshotView;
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
 * Translates inbound network events into mutations on the
 * {@link ClientMatchModel} (durable state, Observer) and info lines via
 * {@link InfoListener} (transient messages).
 *
 * <p>Three event flavours: self-only (filtered by recipient nickname),
 * self-or-other (always updates per-nickname {@link PlayerState}), and
 * room-wide (always processed). See {@link VirtualView} for the
 * per-event-type contract of each {@code @Override} method below.
 *
 * <p>Two additional public methods are not part of {@link VirtualView}:
 * {@link #notifyGameStateSnapshot} (FA4 reconnect full-state restore) and
 * {@link #notifyLeaderboard} (post-match all-time leaderboard).
 *
 * @see ClientMatchModel
 * @see it.polimi.ingsw.client.observer.InfoListener
 * @see it.polimi.ingsw.client.observer.ModelListener
 */
public class ClientMatchEventApplier implements VirtualView {

    private static final Logger LOGGER = Logger.getLogger(ClientMatchEventApplier.class.getName());

    private final ClientMatchModel model;
    private final InfoListener info;

    /**
     * @param model the match model mutated by incoming events
     * @param info  receives human-readable info/error lines for the view
     * @throws NullPointerException if either argument is {@code null}
     */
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
            info.onInfo("Color confirmed: " + colorName + ". Waiting for other players...");
        }
    }

    @Override
    public void notifyColorTaken(String colorName, List<String> assignedColors) {
        model.setAssignedColors(assignedColors);
        info.onInfo("Color " + colorName + " is no longer available.");
    }

    @Override
    public void notifyGameStarted(List<TurnOrderEntryView> turnOrder) {
        model.setTurnOrder(turnOrder);
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        info.onInfo("Game started.");
    }

    @Override
    public void notifyPlaceYourTotem(String recipientNickname, int food, int prestige) {
        model.setCurrentActor(recipientNickname);
        if (!isForMe(recipientNickname)) {
            // Not addressed to me → WAITING (CLI filter blocks 'place'/'pick').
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
        model.incrementRound();
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        // New round starts: hide the resolution overlay from the previous round.
        model.clearEventOverlay();
        info.onInfo("New round ready.");
    }

    @Override
    public void notifyRoundEventsResolving() {
        model.clearEventOverlay();
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING_NEXT_ROUND_ACK);
    }

    @Override
    public void notifyNextRoundAckPending(List<String> pendingNicknames) {
        model.setPendingNextRoundAcks(pendingNicknames);
        boolean iAmPending = pendingNicknames != null && pendingNicknames.contains(model.getNickname());
        if (!iAmPending) {
            model.markMyAckSent();
        }
    }

    @Override
    public void notifyYourTurn(String recipientNickname, int food, int prestige,
                               int picksUpper, int picksLower, String tileLabel) {
        model.setCurrentActor(recipientNickname);
        if (!isForMe(recipientNickname)) {
            // Another player's prompt: drop into WAITING so CLI filter blocks 'pick'/'end'.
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
        // Phase 1 over: WAITING so CLI filter blocks 'place' until next YOUR_TURN.
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        info.onInfo("All totems have been placed.");
    }

    @Override
    public void notifyTotemPlaced(String nickname, int tileIndex) {
        // Local-update tile as occupied: server won't rebroadcast OFFER_TILES_AVAILABLE until next placement.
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
            // Just placed mine → WAITING (CLI filter blocks 'place' until others finish).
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
        // Delta apply so the card disappears before the next snapshot.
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
    public void notifyPickableUpdated(int remainingUpper, int remainingLower,
                                      List<CardView> upperPickable, List<CardView> lowerPickable) {
        model.setPickableCards(upperPickable, lowerPickable);
        model.setRemainingPicks(remainingUpper, remainingLower);
        // No mandatory characters left, only optional buildings remain: suggest "end".
        // (When all mandatory picks are consumed, the server auto-ends; no hint needed.)
        if (model.getInteractionState() == ClientMatchModel.InteractionState.TURN_ACTION
                && upperPickable.isEmpty() && lowerPickable.isEmpty()) {
            info.onInfo("No more picks available. Type \"end\" to pass the turn.");
        }
    }

    @Override
    public void notifyBoardRowsUpdated(List<CardView> upperRow, List<CardView> lowerRow) {
        // Full board snapshot; FINE level since it fires on every refresh.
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
            // Numbering shifts after each pick — remind to refresh.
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
        // Delta computed before mutation; printed only for the local player.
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
        model.setCurrentEraName(eraName);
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
        List<String> lines = new java.util.ArrayList<>();
        for (HuntResultView r : results) {
            if (r.food() == 0 && r.prestige() == 0) continue;
            StringBuilder sb = new StringBuilder(r.nickname()).append(" → ");
            boolean has = false;
            if (r.food() != 0) {
                sb.append(r.food() > 0 ? "+" : "").append(r.food()).append(" food");
                has = true;
            }
            if (r.prestige() != 0) {
                if (has) sb.append(", ");
                sb.append(r.prestige() > 0 ? "+" : "").append(r.prestige()).append(" PP");
            }
            lines.add(sb.toString());
        }
        if (lines.isEmpty()) return;
        model.addEventBlock("Hunt", lines);
    }

    @Override
    public void notifyRitualResolved(List<String> winners, List<String> losers,
                                     int gainPrestige, int losePrestige) {
        List<String> lines = new java.util.ArrayList<>();
        if (winners != null && gainPrestige != 0) {
            for (String w : winners) lines.add(w + " → +" + gainPrestige + " PP");
        }
        if (losers != null && losePrestige != 0) {
            for (String l : losers) lines.add(l + " → -" + losePrestige + " PP");
        }
        if (lines.isEmpty()) return;
        model.addEventBlock("Ritual", lines);
    }

    @Override
    public void notifyPaintingsResolved(List<PaintingsChangeView> changes) {
        if (changes == null || changes.isEmpty()) return;
        List<String> lines = new java.util.ArrayList<>();
        for (PaintingsChangeView c : changes) {
            int d = c.prestigeDelta();
            if (d == 0) continue;
            lines.add(c.nickname() + " → " + (d > 0 ? "+" : "") + d + " PP");
        }
        if (lines.isEmpty()) return;
        model.addEventBlock("Paintings", lines);
    }

    @Override
    public void notifySustentanceResolved(List<SustentanceResultView> results) {
        if (results == null || results.isEmpty()) return;
        List<String> lines = new java.util.ArrayList<>();
        for (SustentanceResultView r : results) {
            if (r.foodPaid() == 0 && r.prestigeLost() == 0) continue;
            StringBuilder sb = new StringBuilder(r.nickname()).append(" → ");
            boolean has = false;
            if (r.foodPaid() != 0) {
                sb.append("-").append(r.foodPaid()).append(" food");
                has = true;
            }
            if (r.prestigeLost() != 0) {
                if (has) sb.append(", ");
                sb.append("-").append(r.prestigeLost()).append(" PP");
            }
            lines.add(sb.toString());
        }
        if (lines.isEmpty()) return;
        model.addEventBlock("Sustentance", lines);
    }
    @Override
    public void notifyGameEnded(List<EndGameScoreView> scores) {
        if (model.getEventOverlayBlocks().isEmpty()){
            model.addEventBlock("Game End", List.of ("Final scores calculated"));
        }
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
        model.setMatchTerminationReason(reason);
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

    /**
     * Restores the full match state on reconnect (FA4 resilience flow):
     * board rows, turn
     * order, offer tiles, every player's resources/colour/collected cards
     * (replacing any stale collections via
     * {@link PlayerState#clearCollectedCards()}), era/round, current actor,
     * pending {@code NEXT_ROUND_ACK}s, and the {@link
     * ClientMatchModel.InteractionState} — derived from {@code gameEnded}/
     * {@code suspended}/{@code interactionState} via
     * {@link #parseInteractionState}, with {@code gameEnded} and
     * {@code suspended} taking precedence over the raw state name.
     *
     * <p>If a snapshot entry's nickname matches this client's own, also
     * updates the "my" food/prestige/colour fields on {@link #model}
     * directly (not just the per-player {@link PlayerState}).
     *
     * @param playerSnapshots     per-player resource/colour/card snapshots
     * @param upperRow            full upper-row card display
     * @param lowerRow            full lower-row card display
     * @param turnOrder           current turn order
     * @param offerTiles          current offer-tile occupancy
     * @param currentEraName      current era name, or {@code null} to leave unchanged
     * @param currentRound        current round number
     * @param currentActor        nickname of the player whose turn it is, or {@code null}
     * @param gameEnded           {@code true} if the match has already ended
     * @param pendingNextRoundAcks nicknames still owing a {@code NEXT_ROUND_ACK}
     * @param interactionState    raw {@link ClientMatchModel.InteractionState} name from the server
     * @param suspended           {@code true} if the match is in the FA4 suspended state
     * @param disconnectedPlayers nicknames currently offline, to restore the disconnect markers
     */
    public void notifyGameStateSnapshot(
            List<PlayerSnapshotView> playerSnapshots,
            List<CardView> upperRow,
            List<CardView> lowerRow,
            List<TurnOrderEntryView> turnOrder,
            List<OfferTileView> offerTiles,
            String currentEraName,
            int currentRound,
            String currentActor,
            boolean gameEnded,
            List<String> pendingNextRoundAcks,
            String interactionState,
            boolean suspended,
            List<String> disconnectedPlayers
    ) {
        model.setBoardDisplay(upperRow, lowerRow);
        model.setTurnOrder(turnOrder);
        model.setAvailableOfferTiles(offerTiles);

        for (PlayerSnapshotView snap : playerSnapshots) {
            PlayerState ps = model.ensurePlayerState(snap.nickname());
            ps.setColor(snap.color());
            ps.setFood(snap.food());
            ps.setPrestige(snap.prestige());
            ps.clearCollectedCards();
            for (CardView c : snap.characters()) ps.addCollectedCard(c);
            for (CardView c : snap.buildings()) ps.addCollectedCard(c);

            if (model.getNickname().equals(snap.nickname())) {
                model.setFood(snap.food());
                model.setPrestige(snap.prestige());
                model.setAssignedColor(snap.color());
            }
        }

        if (currentEraName != null) model.setCurrentEraName(currentEraName);
        model.setCurrentRound(currentRound);
        model.setCurrentActor(currentActor);
        model.setPendingNextRoundAcks(pendingNextRoundAcks);
        model.setDisconnectedPlayers(disconnectedPlayers);

        ClientMatchModel.InteractionState state = gameEnded ? ClientMatchModel.InteractionState.GAME_ENDED
                        : (suspended ? ClientMatchModel.InteractionState.SUSPENDED
                                     : parseInteractionState(interactionState));
        model.setInteractionState(state);

        System.out.println("[reconnect-applied]"
                + " era=" + currentEraName
                + " round=" + currentRound
                + " actor=" + currentActor
                + " state=" + state
                + " suspended=" + suspended
                + " pendingAcks=" + pendingNextRoundAcks);

        model.notifyPlayerStateChanged();
        info.onInfo("Game state restored. You are back in the match.");
    }

    /**
     * Parses {@code name} as a {@link ClientMatchModel.InteractionState},
     * falling back to {@code WAITING} for {@code null} or unrecognised
     * values — a forward-compatibility guard in case the server sends a
     * state name this client version doesn't know about.
     */
    private static ClientMatchModel.InteractionState parseInteractionState(String name) {
        if (name == null) return ClientMatchModel.InteractionState.WAITING;
        try { return ClientMatchModel.InteractionState.valueOf(name); }
        catch (IllegalArgumentException ex) { return ClientMatchModel.InteractionState.WAITING; }
    }

    /**
     * Stores the post-match all-time leaderboard for {@code playerCount}-player
     * games and this client's rank within it.
     *
     * @param playerCount the player count this leaderboard applies to
     * @param entries     the leaderboard entries (already ranked)
     * @param myPositions map from nickname to rank for the just-finished
     *                    game; this client's entry (if any) becomes
     *                    {@link ClientMatchModel#getMyLeaderboardPosition()}
     *                    (0 if absent)
     */
    public void notifyLeaderboard(int playerCount, List<LeaderboardEntryView> entries,
                                  Map<String, Integer> myPositions) {
        // myPositions: nickname → rank for the just-finished game.
        int myPosition = 0;
        if (myPositions != null) {
            Integer mine = myPositions.get(model.getNickname());
            if (mine != null) myPosition = mine;
        }
        model.setLeaderboard(playerCount, entries, myPosition);
    }

    /**
     * Returns {@code true} if {@code recipientNickname} (after normalisation)
     * matches this model's nickname, or if it is {@code null} (room-wide
     * events have no recipient and are implicitly "for everyone").
     */
    private boolean isForMe(String recipientNickname) {
        // Normalise on receive too — defence in depth. model.getNickname()
        // is stored normalised by the constructor / setter.
        if (recipientNickname == null) return true;
        return model.getNickname().equals(
                IdentityNormalizer.normalizeOptionalNickname(recipientNickname));
    }
}
