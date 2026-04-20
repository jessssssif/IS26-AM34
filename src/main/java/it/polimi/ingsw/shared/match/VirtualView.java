package it.polimi.ingsw.shared.match;

import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.List;

/**
 * Strongly-typed server-to-client notification contract for in-game events.
 */
public interface VirtualView {

    void showError(String recipientNickname, String message);

    void notifyPreparationComplete(
            int playerCount,
            List<PlayerResourceView> players,
            int upperRowSize,
            int lowerRowSize
    );

    void notifyColorAssigned(String recipientNickname, String colorName);

    void notifyColorTaken(String colorName, List<String> assignedColors);

    void notifyGameStarted(List<TurnOrderEntryView> turnOrder);

    void notifyPlaceYourTotem(String recipientNickname, int food, int prestige);

    void notifyNewRoundReady();

    void notifyYourTurn(String recipientNickname, int food, int prestige);

    void notifyAllTotemsPlaced();

    void notifyTotemPlaced(String nickname, int tileIndex);

    void notifyTotemReturned(String nickname, int positionInOrderTile, int foodBonus);

    void notifyLastPositionPenalty(String nickname, int prestige);

    void notifyCardRemovedFromUpper(String cardType);

    void notifyCardRemovedFromLower(String cardType);

    void notifyUpperMovedToLower(int movedCount);

    void notifyLowerDiscarded(int discardedCount);

    void notifyUpperRefilled(int cardCount);

    void notifyLowerRefilled(int cardCount);

    void notifyPickableUpdated(List<String> upperPickable, List<String> lowerPickable);

    void notifyCardPicked(String recipientNickname, String cardType, int food, int prestige);

    void notifyCharacterAdded(String recipientNickname, String characterType, int food);

    void notifyBuildingAdded(String recipientNickname, String buildingName, int costPaid, int food);

    void notifyFoodChanged(String recipientNickname, int food);

    void notifyPrestigeChanged(String recipientNickname, int prestige);

    void notifyNewEra(String eraName, List<String> newBuildings);

    void notifyGameEnded(List<EndGameScoreView> scores);
}
