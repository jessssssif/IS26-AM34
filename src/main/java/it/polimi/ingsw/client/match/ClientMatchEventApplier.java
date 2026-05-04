package it.polimi.ingsw.client.match;

import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.shared.match.VirtualView;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.List;
import java.util.Objects;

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
    public void notifyGameStarted(List<TurnOrderEntryView> turnOrder) {
        model.setTurnOrder(turnOrder);
        info.onInfo("Game started.");
    }

    @Override
    public void notifyPlaceYourTotem(String recipientNickname, int food, int prestige) {
        if (!isForMe(recipientNickname)) {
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
    public void notifyYourTurn(String recipientNickname, int food, int prestige) {
        if (!isForMe(recipientNickname)) {
            info.onInfo("It's " + recipientNickname + "'s turn to pick. Waiting...");
            return;
        }
        model.setFood(food);
        model.setPrestige(prestige);
        model.setInteractionState(ClientMatchModel.InteractionState.TURN_ACTION);
        info.onInfo("Your action: pick a card. "
                + "Specify the position: e.g. \"pick upper 1\" or \"pick lower 2\".");
    }

    @Override
    public void notifyAllTotemsPlaced() {
        info.onInfo("All totems have been placed.");
    }

    @Override
    public void notifyTotemPlaced(String nickname, int tileIndex) {
        info.onInfo(nickname + " placed totem on tile " + tileIndex + ".");
    }

    @Override
    public void notifyTotemReturned(String nickname, int positionInOrderTile, int foodBonus) {
        info.onInfo(
                nickname + " returned to turn order position " + positionInOrderTile
                        + " (food bonus: " + foodBonus + ")."
        );
    }

    @Override
    public void notifyLastPositionPenalty(String nickname, int prestige) {
        info.onInfo(nickname + " resolved last-position penalty (prestige now: " + prestige + ").");
    }

    @Override
    public void notifyCardRemovedFromUpper(String cardType) {
        info.onInfo("Upper row no longer holds: " + cardType + ".");
    }

    @Override
    public void notifyCardRemovedFromLower(String cardType) {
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
    }

    @Override
    public void notifyCardPicked(String recipientNickname, String cardType, int food, int prestige) {
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        ps.setFood(food);
        ps.setPrestige(prestige);
        model.notifyPlayerStateChanged();
        if (isForMe(recipientNickname)) {
            model.setFood(food);
            model.setPrestige(prestige);
            info.onInfo("You picked: " + cardType + ".");
        } else {
            info.onInfo(recipientNickname + " picked: " + cardType + ".");
        }
    }

    @Override
    public void notifyCharacterAdded(String recipientNickname, String characterType, int food) {
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        ps.setFood(food);
        ps.addCollectedCard(characterType);
        model.notifyPlayerStateChanged();
        if (isForMe(recipientNickname)) {
            model.setFood(food);
            info.onInfo("You added a character to your tribe: " + characterType + ".");
        } else {
            info.onInfo(recipientNickname + " added a character: " + characterType + ".");
        }
    }

    @Override
    public void notifyBuildingAdded(String recipientNickname, String buildingName, int costPaid, int food) {
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        ps.setFood(food);
        ps.addCollectedCard(buildingName);
        model.notifyPlayerStateChanged();
        if (isForMe(recipientNickname)) {
            model.setFood(food);
            info.onInfo("You added a building to your tribe: " + buildingName
                    + " (cost: " + costPaid + ").");
        } else {
            info.onInfo(recipientNickname + " added a building: " + buildingName
                    + " (cost: " + costPaid + ").");
        }
    }

    @Override
    public void notifyFoodChanged(String recipientNickname, int food) {
        PlayerState ps = model.ensurePlayerState(recipientNickname);
        ps.setFood(food);
        model.notifyPlayerStateChanged();
        if (isForMe(recipientNickname)) {
            model.setFood(food);
        }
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
    public void notifyNewEra(String eraName, List<String> newBuildings) {
        info.onInfo("New era started: " + eraName + ".");
    }

    @Override
    public void notifyGameEnded(List<EndGameScoreView> scores) {
        model.setFinalScores(scores);
        model.setInteractionState(ClientMatchModel.InteractionState.GAME_ENDED);
        info.onInfo("Game ended.");
    }

    public void notifyExtraTurnAction(String recipientNickname) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setInteractionState(ClientMatchModel.InteractionState.EXTRA_TURN_ACTION);
        info.onInfo("Extra turn action: pick 1 card from upper row or skip.");
    }

    public void notifyExtraTurnSkipped(String recipientNickname) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        info.onInfo("Extra turn skipped.");
    }

    public void notifyTurnEnded(String recipientNickname) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        info.onInfo("Turn ended. Waiting for the next action.");
    }

    public void notifyLeaderboard(int playerCount, List<LeaderboardEntryView> entries) {
        model.setLeaderboard(playerCount, entries);
    }

    private boolean isForMe(String recipientNickname) {
        return recipientNickname == null || model.getNickname().equals(recipientNickname);
    }
}
