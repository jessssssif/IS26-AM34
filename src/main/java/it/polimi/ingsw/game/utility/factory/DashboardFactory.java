package it.polimi.ingsw.game.utility.factory;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.game.model.dashboard.PositionCard;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory for building the {@link Dashboard} and its sub-components.
 *
 * <h3>Offer tile layout (from rulebook)</h3>
 * There are 7 tiles labelled A–G, placed left to right in alphabetical order.
 * Some tiles require a minimum player count:
 * <ul>
 *   <li>Tile A : 5-player only → action = take 3 food (no card picks)</li>
 *   <li>Tile B : all players  → 1 pick from lower row</li>
 *   <li>Tile C : all players  → 1 pick from upper row</li>
 *   <li>Tile D : 3+ players   → 2 pick lower row /li>
 *   <li>Tile E : all players  → 1 picks upper + 1 pick lower /li>
 *   <li>Tile F : all players  → 2 pick upper row /li>
 *   <li>Tile G : 4+ players   → 2 picks upper row + 1 pick lower row/li>
 *
 **/
public class DashboardFactory {

    // ── Offer tile definitions ─────────────────────────────────────────────
    //   Each row: { letterOrder, minPlayers, picksFromUpper, picksFromLower, foodAction }

    private static final int[][] OFFER_TILE_DEFS = {
            // letterOrder, minPlayers, picksFromUpper, picksFromLower, foodAction
            {0, 5, 0, 0, 3}, // A: 5-player only, 3 food (no card picks)
            {1, 2, 0, 1, 0}, // B: always, 1 lower
            {2, 2, 1, 0, 0}, // C: always, 1 upper
            {3, 3, 0, 2, 0}, // D: 3+ player, 2 lower
            {4, 2, 1, 1, 0}, // E: always, 1 upper + 1 lower
            {5, 2, 2, 0, 0}, // F: always, 2 upper
            {6, 4, 2, 1, 0}, // G: 4+ players, 2 upper + lower
    };

    // ── Dashboard factory ─────────────────────────────────────────────────

    /**
     * Builds a fully initialised {@link Dashboard} for the given player count.
     * Rows and decks are empty; the caller (PreparationController) fills them.
     */
    public static Dashboard create(int playerCount) {
        List<PositionCard> leaderboard = buildLeaderboard(playerCount);
        List<OfferCard> offerCards = buildOfferTrace(playerCount);
        OfferTrace offerTrace = new OfferTrace(offerCards);
        List<Card> upperRow = new ArrayList<>();
        List<Card> lowerRow = new ArrayList<>();
        List<Card> tribalDeque = new ArrayList<>();
        List<BuildingCard> buildingDeque = new ArrayList<>();
        List<BuildingCard> upperBuildings = new ArrayList<>();
        List<BuildingCard> lowerBuildings = new ArrayList<>();

        return new Dashboard(
                upperRow, lowerRow, offerTrace, leaderboard,
                tribalDeque, buildingDeque,
                null,            // listener wired later by GameStateController
                upperBuildings, lowerBuildings,
                Era.I
        );
    }

    // ── Turn order tile (leaderboard) ──────────────────────────────────────

    /**
     * Generates the turn-order leaderboard (PositionCards) for the session.
     *
     * @param playerCount total number of players
     * @return a list of PositionCards containing specific bonuses based on player count
     */
    public static List<PositionCard> buildLeaderboard(int playerCount) {
        List<PositionCard> deck = new ArrayList<>();
        for (int i = 0; i < playerCount; i++) {
            deck.add(createPositionCard(i, playerCount));
        }
        return deck;
    }
    /**
     * Internal helper to assign specific bonuses or penalties to each leaderboard slot.
     * <p>
     * Rewards are scaled by player count:
     * <ul>
     * <li>1st Place: +1 food (2p), +2 food (3/4p), or +3 food (5p).</li>
     * <li>2nd Place: Penalty (2p), Null (3/4p), or +1 food (5p).</li>
     * <li>Last Place: Penalty of -1 food or -2 Prestige points.</li>
     * </ul>
     *
     * @param index the slot index (0 = first to act)
     * @param playerCount total players in the game
     * @return a PositionCard with the calculated bonus/malus
     */
    private static PositionCard createPositionCard(int index, int playerCount) {
        if (index == 0) {
            switch (playerCount) {
                case 2:
                    return new PositionCard(1, 0, null);
                case 3:
                case 4:
                    return new PositionCard(2, 0, null);
                case 5:
                    return new PositionCard(3, 0, null);
                default:
                    return new PositionCard(0, 0, null);
            }

        }
        if (index == 1) {
            switch (playerCount) {
                case 2:
                    return new PositionCard(-1, -2, null);
                case 3:
                    return new PositionCard(0, 0, null);
                case 4:
                case 5:
                    return new PositionCard(1, 0, null);
                default:
                    return new PositionCard(0, 0, null);
            }

        }
        if (index == 2) {
            switch (playerCount) {
                case 3:
                    return new PositionCard(-1, -2, null);
                case 4:
                case 5:
                    return new PositionCard(0, 0, null);
                default:
                    return new PositionCard(0, 0, null);
            }
        }

        if (index == 3) {
            if (playerCount == 4) return new PositionCard(-1, -2, null);
            else return new PositionCard(0, 0, null);
        }

        if (index == 4 && playerCount == 5) {
            return new PositionCard(-1, -2, null);
        }


        if (playerCount >= 2 && playerCount <= 5) {
            System.err.println("[DashboardFactory] Unexpected state: no PositionCard matched for index=" + index + ", playerCount=" + playerCount);
        }
        return new PositionCard(0, 0, null);
    }

    // ── Offer track ────────────────────────────────────────────────────────

    /**
     * Builds the offer track for {@code playerCount} players.
     * Tiles are filtered by minimum player count and ordered A–G (letterOrder ascending).
     */
    public static List<OfferCard> buildOfferTrace(int playerCount) {
        List<OfferCard> slots = new ArrayList<>();
        for (int[] def : OFFER_TILE_DEFS) {
            int letterOrder   = def[0];
            int minPlayers    = def[1];
            int picksFromUpper = def[2];
            int picksFromLower = def[3];
            int foodAction    = def[4];

            if (playerCount >= minPlayers) {
                slots.add(new OfferCard(null, foodAction, letterOrder, picksFromLower, picksFromUpper));
            }
        }
        return slots;
    }

    // ── Deck list helpers ─────────────────────────────────────────────────

    /** Returns an empty mutable list for the tribal deck. */
    public static List<Card> buildCardDequeByPlayerCount() {
        return new ArrayList<>();
    }

    /** Returns an empty mutable list for the building deck. */
    public static List<BuildingCard> buildBuildingCardDequeByPlayerCount() {
        return new ArrayList<>();
    }
}