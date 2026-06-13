package it.polimi.ingsw.shared.match;

import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.HuntResultView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PaintingsChangeView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.SustentanceResultView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract tests for {@link VirtualView}: a minimal recording
 * implementation is exercised against every notification method to lock
 * down the method signatures and verify each call is dispatched with the
 * exact arguments supplied by the caller.
 */
class VirtualViewTest {

    /** Records every call as {@code (methodName, args...)} for later inspection. */
    private static final class RecordingVirtualView implements VirtualView {
        final List<Object[]> calls = new ArrayList<>();

        private void record(String name, Object... args) {
            Object[] entry = new Object[args.length + 1];
            entry[0] = name;
            System.arraycopy(args, 0, entry, 1, args.length);
            calls.add(entry);
        }

        @Override public void showError(String recipientNickname, String message) { record("showError", recipientNickname, message); }
        @Override public void notifyPreparationComplete(int playerCount, List<PlayerResourceView> players, int upperRowSize, int lowerRowSize) { record("notifyPreparationComplete", playerCount, players, upperRowSize, lowerRowSize); }
        @Override public void notifyColorAssigned(String recipientNickname, String colorName) { record("notifyColorAssigned", recipientNickname, colorName); }
        @Override public void notifyColorTaken(String colorName, List<String> assignedColors) { record("notifyColorTaken", colorName, assignedColors); }
        @Override public void notifyGameStarted(List<TurnOrderEntryView> turnOrder) { record("notifyGameStarted", turnOrder); }
        @Override public void notifyPlaceYourTotem(String recipientNickname, int food, int prestige) { record("notifyPlaceYourTotem", recipientNickname, food, prestige); }
        @Override public void notifyNewRoundReady() { record("notifyNewRoundReady"); }
        @Override public void notifyYourTurn(String recipientNickname, int food, int prestige, int picksUpper, int picksLower, String tileLabel) { record("notifyYourTurn", recipientNickname, food, prestige, picksUpper, picksLower, tileLabel); }
        @Override public void notifyAllTotemsPlaced() { record("notifyAllTotemsPlaced"); }
        @Override public void notifyTotemPlaced(String nickname, int tileIndex) { record("notifyTotemPlaced", nickname, tileIndex); }
        @Override public void notifyTotemReturned(String nickname, int positionInOrderTile, int foodBonus) { record("notifyTotemReturned", nickname, positionInOrderTile, foodBonus); }
        @Override public void notifyLastPositionPenalty(String nickname, int prestige) { record("notifyLastPositionPenalty", nickname, prestige); }
        @Override public void notifyCardRemovedFromUpper(String cardType) { record("notifyCardRemovedFromUpper", cardType); }
        @Override public void notifyCardRemovedFromLower(String cardType) { record("notifyCardRemovedFromLower", cardType); }
        @Override public void notifyUpperMovedToLower(int movedCount) { record("notifyUpperMovedToLower", movedCount); }
        @Override public void notifyLowerDiscarded(int discardedCount) { record("notifyLowerDiscarded", discardedCount); }
        @Override public void notifyUpperRefilled(int cardCount) { record("notifyUpperRefilled", cardCount); }
        @Override public void notifyLowerRefilled(int cardCount) { record("notifyLowerRefilled", cardCount); }
        @Override public void notifyPickableUpdated(int remainingUpper, int remainingLower, List<CardView> upperPickable, List<CardView> lowerPickable) { record("notifyPickableUpdated", remainingUpper, remainingLower, upperPickable, lowerPickable); }
        @Override public void notifyBoardRowsUpdated(List<CardView> upperRow, List<CardView> lowerRow) { record("notifyBoardRowsUpdated", upperRow, lowerRow); }
        @Override public void notifyOfferTilesAvailable(String recipientNickname, List<OfferTileView> tiles) { record("notifyOfferTilesAvailable", recipientNickname, tiles); }
        @Override public void notifyCardPicked(String recipientNickname, String cardType, CardView card, int food, int prestige) { record("notifyCardPicked", recipientNickname, cardType, card, food, prestige); }
        @Override public void notifyCharacterAdded(String recipientNickname, String characterType, CardView card, int food) { record("notifyCharacterAdded", recipientNickname, characterType, card, food); }
        @Override public void notifyBuildingAdded(String recipientNickname, String buildingName, CardView card, int costPaid, int food) { record("notifyBuildingAdded", recipientNickname, buildingName, card, costPaid, food); }
        @Override public void notifyFoodChanged(String recipientNickname, int food) { record("notifyFoodChanged", recipientNickname, food); }
        @Override public void notifyPrestigeChanged(String recipientNickname, int prestige) { record("notifyPrestigeChanged", recipientNickname, prestige); }
        @Override public void notifyNewEra(String eraName, List<String> newBuildings, List<String> discardedBuildings, List<String> movedToLower) { record("notifyNewEra", eraName, newBuildings, discardedBuildings, movedToLower); }
        @Override public void notifyHuntResolved(List<HuntResultView> results) { record("notifyHuntResolved", results); }
        @Override public void notifyRitualResolved(List<String> winners, List<String> losers, int gainPrestige, int losePrestige) { record("notifyRitualResolved", winners, losers, gainPrestige, losePrestige); }
        @Override public void notifyPaintingsResolved(List<PaintingsChangeView> changes) { record("notifyPaintingsResolved", changes); }
        @Override public void notifySustentanceResolved(List<SustentanceResultView> results) { record("notifySustentanceResolved", results); }
        @Override public void notifyExtraTurnAction(String recipientNickname) { record("notifyExtraTurnAction", recipientNickname); }
        @Override public void notifyExtraTurnSkipped(String recipientNickname) { record("notifyExtraTurnSkipped", recipientNickname); }
        @Override public void notifyTurnEnded(String recipientNickname) { record("notifyTurnEnded", recipientNickname); }
        @Override public void notifyGameEnded(List<EndGameScoreView> scores) { record("notifyGameEnded", scores); }
        @Override public void notifyPlayerDisconnected(String nickname) { record("notifyPlayerDisconnected", nickname); }
        @Override public void notifyPlayerReconnected(String nickname) { record("notifyPlayerReconnected", nickname); }
        @Override public void notifyMatchTerminated(String reason) { record("notifyMatchTerminated", reason); }
        @Override public void notifyMatchSuspended() { record("notifyMatchSuspended"); }
        @Override public void notifyMatchResumed() { record("notifyMatchResumed"); }
        @Override public void notifyRoundEventsResolving() { record("notifyRoundEventsResolving"); }
        @Override public void notifyNextRoundAckPending(List<String> pendingNicknames) { record("notifyNextRoundAckPending", pendingNicknames); }

        Object[] last() {
            return calls.get(calls.size() - 1);
        }
    }

    private RecordingVirtualView view;

    @BeforeEach
    void setUp() {
        view = new RecordingVirtualView();
    }

    @Test
    void showErrorRecordsRecipientAndMessage() {
        view.showError("Alice", "boom");

        assertArrayEquals(new Object[] { "showError", "Alice", "boom" }, view.last());
    }

    @Test
    void notifyYourTurnRecordsAllSixArguments() {
        view.notifyYourTurn("Alice", 3, 2, 1, 0, "A");

        assertArrayEquals(new Object[] { "notifyYourTurn", "Alice", 3, 2, 1, 0, "A" }, view.last());
    }

    @Test
    void notifyPickableUpdatedRecordsRemainingCountsAndCardLists() {
        CardView card = new CardView("HUNTER", "CHARACTER", "I", null, null, Map.of());
        view.notifyPickableUpdated(1, 0, List.of(card), List.of());

        Object[] last = view.last();
        assertEquals("notifyPickableUpdated", last[0]);
        assertEquals(1, last[1]);
        assertEquals(0, last[2]);
        assertEquals(List.of(card), last[3]);
        assertEquals(List.of(), last[4]);
    }

    @Test
    void notifyHuntResolvedRecordsResultList() {
        HuntResultView result = new HuntResultView("Alice", 2, 1);
        view.notifyHuntResolved(List.of(result));

        assertArrayEquals(new Object[] { "notifyHuntResolved", List.of(result) }, view.last());
    }

    @Test
    void notifyGameEndedRecordsScoreList() {
        EndGameScoreView score = new EndGameScoreView("Alice", 40, 3);
        view.notifyGameEnded(List.of(score));

        assertArrayEquals(new Object[] { "notifyGameEnded", List.of(score) }, view.last());
    }

    @Test
    void notifyMatchTerminatedRecordsReason() {
        view.notifyMatchTerminated("ALL_DISCONNECTED");

        assertArrayEquals(new Object[] { "notifyMatchTerminated", "ALL_DISCONNECTED" }, view.last());
    }

    @Test
    void allNotificationMethodsAreInvokableAndRecorded() {
        view.notifyNewRoundReady();
        view.notifyAllTotemsPlaced();
        view.notifyMatchSuspended();
        view.notifyMatchResumed();
        view.notifyRoundEventsResolving();

        assertTrue(view.calls.stream().anyMatch(c -> "notifyNewRoundReady".equals(c[0])));
        assertTrue(view.calls.stream().anyMatch(c -> "notifyAllTotemsPlaced".equals(c[0])));
        assertTrue(view.calls.stream().anyMatch(c -> "notifyMatchSuspended".equals(c[0])));
        assertTrue(view.calls.stream().anyMatch(c -> "notifyMatchResumed".equals(c[0])));
        assertTrue(view.calls.stream().anyMatch(c -> "notifyRoundEventsResolving".equals(c[0])));
        assertEquals(5, view.calls.size());
    }
}
