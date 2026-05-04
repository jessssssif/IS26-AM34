package it.polimi.ingsw.client.match;

import it.polimi.ingsw.client.view.ClientView;
import it.polimi.ingsw.shared.match.VirtualView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.List;
import java.util.Objects;

/**
 * Client-side in-game notification adapter.
 */
public class ClientMatchEventApplier implements VirtualView {

    private final ClientMatchModel model;
    private final ClientView view;

    public ClientMatchEventApplier(ClientMatchModel model, ClientView view) {
        this.model = Objects.requireNonNull(model, "model cannot be null");
        this.view = Objects.requireNonNull(view, "view cannot be null");
    }

    @Override
    public void showError(String recipientNickname, String message) {
        if (isForMe(recipientNickname)) {
            view.showError(message);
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
        view.showInfo("Game setup complete (" + playerCount + " players). Choose your color.");
        view.renderGame(model);
    }

    @Override
    public void notifyColorAssigned(String recipientNickname, String colorName) {
        if (isForMe(recipientNickname)) {
            model.setAssignedColor(colorName);
            model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
            view.showInfo("Color confirmed: " + colorName + ".");
            view.renderGame(model);
        }
    }

    @Override
    public void notifyColorTaken(String colorName, List<String> assignedColors) {
        view.showInfo("Color " + colorName + " is no longer available.");
    }

    @Override
    public void notifyGameStarted(List<TurnOrderEntryView> turnOrder) {
        model.setTurnOrder(turnOrder);
        view.showInfo("Game started.");
        view.renderGame(model);
    }

    @Override
    public void notifyPlaceYourTotem(String recipientNickname, int food, int prestige) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setFood(food);
        model.setPrestige(prestige);
        model.setInteractionState(ClientMatchModel.InteractionState.PLACE_TOTEM);
        view.showInfo("Your action: place your totem.");
        view.renderGame(model);
    }

    @Override
    public void notifyNewRoundReady() {
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        view.showInfo("New round ready.");
        view.renderGame(model);
    }

    @Override
    public void notifyYourTurn(String recipientNickname, int food, int prestige) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setFood(food);
        model.setPrestige(prestige);
        model.setInteractionState(ClientMatchModel.InteractionState.TURN_ACTION);
        view.showInfo("Your action: resolve your offer tile.");
        view.renderGame(model);
    }

    @Override
    public void notifyAllTotemsPlaced() {
        view.showInfo("All totems have been placed.");
    }

    @Override
    public void notifyTotemPlaced(String nickname, int tileIndex) {
        view.showInfo(nickname + " placed totem on tile " + tileIndex + ".");
    }

    @Override
    public void notifyTotemReturned(String nickname, int positionInOrderTile, int foodBonus) {
        view.showInfo(
                nickname + " returned to turn order position " + positionInOrderTile
                        + " (food bonus: " + foodBonus + ")."
        );
    }

    @Override
    public void notifyLastPositionPenalty(String nickname, int prestige) {
        view.showInfo(nickname + " resolved last-position penalty (prestige now: " + prestige + ").");
    }

    @Override
    public void notifyCardRemovedFromUpper(String cardType) {
        view.showInfo("Upper row card removed: " + cardType + ".");
    }

    @Override
    public void notifyCardRemovedFromLower(String cardType) {
        view.showInfo("Lower row card removed: " + cardType + ".");
    }

    @Override
    public void notifyUpperMovedToLower(int movedCount) {
        view.showInfo("Moved " + movedCount + " cards from upper to lower row.");
    }

    @Override
    public void notifyLowerDiscarded(int discardedCount) {
        view.showInfo("Discarded " + discardedCount + " cards from lower row.");
    }

    @Override
    public void notifyUpperRefilled(int cardCount) {
        view.showInfo("Upper row refilled with " + cardCount + " cards.");
    }

    @Override
    public void notifyLowerRefilled(int cardCount) {
        view.showInfo("Lower row refilled with " + cardCount + " cards.");
    }

    @Override
    public void notifyPickableUpdated(List<String> upperPickable, List<String> lowerPickable) {
        model.setPickableCards(upperPickable, lowerPickable);
        view.renderGame(model);
    }

    @Override
    public void notifyCardPicked(String recipientNickname, String cardType, int food, int prestige) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setFood(food);
        model.setPrestige(prestige);
        view.showInfo("Card picked: " + cardType + ".");
        view.renderGame(model);
    }

    @Override
    public void notifyCharacterAdded(String recipientNickname, String characterType, int food) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setFood(food);
        view.showInfo("Character added: " + characterType + ".");
        view.renderGame(model);
    }

    @Override
    public void notifyBuildingAdded(String recipientNickname, String buildingName, int costPaid, int food) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setFood(food);
        view.showInfo("Building added: " + buildingName + " (cost: " + costPaid + ").");
        view.renderGame(model);
    }

    @Override
    public void notifyFoodChanged(String recipientNickname, int food) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setFood(food);
        view.renderGame(model);
    }

    @Override
    public void notifyPrestigeChanged(String recipientNickname, int prestige) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setPrestige(prestige);
        view.renderGame(model);
    }

    @Override
    public void notifyNewEra(String eraName, List<String> newBuildings) {
        view.showInfo("New era started: " + eraName + ".");
    }

    @Override
    public void notifyGameEnded(List<EndGameScoreView> scores) {
        model.setFinalScores(scores);
        model.setInteractionState(ClientMatchModel.InteractionState.GAME_ENDED);
        view.showInfo("Game ended.");
        view.renderGame(model);
    }

    public void notifyExtraTurnAction(String recipientNickname) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setInteractionState(ClientMatchModel.InteractionState.EXTRA_TURN_ACTION);
        view.showInfo("Extra turn action: pick 1 card from upper row or skip.");
        view.renderGame(model);
    }

    public void notifyExtraTurnSkipped(String recipientNickname) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        view.showInfo("Extra turn skipped.");
        view.renderGame(model);
    }

    public void notifyTurnEnded(String recipientNickname) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        view.showInfo("Turn ended. Waiting for the next action.");
        view.renderGame(model);
    }

    public void notifyLeaderboard(int playerCount, List<LeaderboardEntryView> entries) {
        model.setLeaderboard(playerCount, entries);
        view.renderGame(model);
    }

    private boolean isForMe(String recipientNickname) {
        return recipientNickname == null || model.getNickname().equals(recipientNickname);
    }
}
