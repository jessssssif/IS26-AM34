package it.polimi.ingsw.shared.match;

import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.HuntResultView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PaintingsChangeView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.SustentanceResultView;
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

    /**
     * Sent at the start of the recipient's pick action turn.
     *
     * @param picksUpper number of picks the player can take from the
     *                   upper row (per their offer tile)
     * @param picksLower number of picks the player can take from the
     *                   lower row
     * @param tileLabel  user-friendly tile letter ("A".."G")
     */
    void notifyYourTurn(String recipientNickname, int food, int prestige,
                        int picksUpper, int picksLower, String tileLabel);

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

    /**
     * Pushes the current pickable rows to the recipient. Cards are
     * delivered as {@link CardView} so the client can render kind,
     * era and per-kind extras (meal, stars, discount, icon, cost,
     * ...).
     */
    void notifyPickableUpdated(List<CardView> upperPickable, List<CardView> lowerPickable);

    /**
     * Pushes the full visible content of the upper/lower rows — every
     * card on the physical board, regardless of pickability. Used by
     * the client to render the board exactly as it looks on the
     * tabletop: events visible (but never pickable), buildings
     * visible (even unaffordable ones), characters visible. The
     * client should validate any pick attempt against
     * {@link #notifyPickableUpdated} instead.
     */
    void notifyBoardRowsUpdated(List<CardView> upperRow, List<CardView> lowerRow);

    /**
     * Sent when it is the recipient's turn to place their totem,
     * delivering the full offer-track snapshot so the client can
     * render the available tiles with their picks/food/occupied
     * state.
     */
    void notifyOfferTilesAvailable(String recipientNickname, List<OfferTileView> tiles);

    /**
     * @param cardType identity name of the picked card ("CONSTRUCTOR",
     *                 "WALL", "HUNT") — the bare token clients can
     *                 use as a key.
     * @param card     full {@link CardView} for rich rendering: kind,
     *                 era, per-kind extras (meal, stars, discount,
     *                 icon, cost...). Clients render
     *                 {@code mario picked: CONSTRUCTOR (CHARACTER, era I,
     *                 discount=1, playersNumber=2)}.
     */
    void notifyCardPicked(String recipientNickname, String cardType, CardView card,
                          int food, int prestige);

    /**
     * @param card the {@link CardView} of the character — full details
     *             so {@code show <nick>} can list it as
     *             {@code CONSTRUCTOR (CHARACTER, era I, discount=1, ...)}.
     */
    void notifyCharacterAdded(String recipientNickname, String characterType, CardView card,
                              int food);

    /**
     * @param card the {@link CardView} of the building — full details
     *             so {@code show <nick>} can list it with cost and era.
     */
    void notifyBuildingAdded(String recipientNickname, String buildingName, CardView card,
                             int costPaid, int food);

    void notifyFoodChanged(String recipientNickname, int food);

    void notifyPrestigeChanged(String recipientNickname, int prestige);

    void notifyNewEra(String eraName, List<String> newBuildings,
                      List<String> discardedBuildings, List<String> movedToLower);

    /**
     * Round-end Hunt resolution: each player gains food / prestige
     * proportional to their Hunter count (plus any HuntBoost bonus).
     * Broadcast — every client receives the full per-player breakdown.
     */
    void notifyHuntResolved(List<HuntResultView> results);

    /**
     * Round-end Ritual resolution: player(s) with the most Shaman
     * stars gain {@code gainPrestige}; player(s) with the fewest lose
     * {@code losePrestige} (unless shielded by a RitualShield). The
     * winners/losers lists are nicknames in the order produced by
     * the model.
     */
    void notifyRitualResolved(List<String> winners, List<String> losers,
                              int gainPrestige, int losePrestige);

    /**
     * Round-end Paintings resolution: each player's prestige delta is
     * negative (penalty) when they have at most {@code penaltyThreshold}
     * Artists, or positive (gain per Artist) when they have more.
     */
    void notifyPaintingsResolved(List<PaintingsChangeView> changes);

    /**
     * Round-end Sustentance resolution: each player pays one food per
     * Character (less Picker / DiscountSustentance offsets); any
     * character left unfed costs {@code prestigeLost} PP. Always the
     * last event resolved in the round.
     */
    void notifySustentanceResolved(List<SustentanceResultView> results);

    /**
     * The recipient is granted an Extra Turn (from an {@code ExtraTurn}
     * building they own): they may pick 1 additional Character or Building
     * card from the upper row, paying any cost normally, or skip.
     * Triggered after every totem has been returned to the turn-order tile,
     * before round-end events resolve.
     */
    void notifyExtraTurnAction(String recipientNickname);

    /** The recipient declined their Extra Turn opportunity. */
    void notifyExtraTurnSkipped(String recipientNickname);

    /**
     * The recipient's normal turn has finished. Sent after the player has
     * placed their totem and any on-pick effects have been resolved, so
     * the client can clear interaction state and wait for the next prompt.
     */
    void notifyTurnEnded(String recipientNickname);

    void notifyGameEnded(List<EndGameScoreView> scores);

    void notifyPlayerDisconnected(String nickname);

    void notifyPlayerReconnected(String nickname);

    void notifyMatchTerminated(String reason);

    void notifyMatchSuspended();

    void notifyMatchResumed();
}
