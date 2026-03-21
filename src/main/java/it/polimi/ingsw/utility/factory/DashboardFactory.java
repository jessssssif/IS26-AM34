package it.polimi.ingsw.utility.factory;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.dashboard.OfferTrace;
import it.polimi.ingsw.model.dashboard.PositionCard;
import it.polimi.ingsw.model.enums.Era;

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
 *   <li>Tile D : all players  → 1 pick lower + 1 pick upper</li>
 *   <li>Tile E : all players  → 2 picks upper + 1 pick lower (confirmed by rulebook example)</li>
 *   <li>Tile F : 4+ players   → 1 pick upper + 1 pick lower (best guess; TODO confirm with tiles)</li>
 *   <li>Tile G : 3+ players   → 2 picks upper (best guess; TODO confirm with tiles)</li>
 * </ul>
 * Tiles are filtered by player count, then concatenated left-to-right by letter.
 *
 * <h3>Turn order tile (leaderboard) slot bonuses (from rulebook example)</h3>
 * <ul>
 *   <li>Slot 1 (first/top) : +3 food</li>
 *   <li>Slot 2             : +1 food</li>
 *   <li>Slots 3 … n-1      : 0 food</li>
 *   <li>Slot n (last)      : malus — must pay 1 food, or lose 2 PP if unable</li>
 * </ul>
 */
public class DashboardFactory {

    // ── Offer tile definitions ─────────────────────────────────────────────
    //   Each row: { letterOrder, minPlayers, picksFromUpper, picksFromLower, foodAction }

    private static final int[][] OFFER_TILE_DEFS = {
        // letterOrder, minPlayers, picksFromUpper, picksFromLower, foodAction
        { 0, 5, 0, 0, 3 }, // A: 5-player only, 3 food (no card picks)
        { 1, 2, 0, 1, 0 }, // B: always, 1 lower
        { 2, 2, 1, 0, 0 }, // C: always, 1 upper
        { 3, 2, 1, 1, 0 }, // D: always, 1 upper + 1 lower
        { 4, 2, 2, 1, 0 }, // E: always, 2 upper + 1 lower (confirmed by rules example)
        { 5, 4, 1, 1, 0 }, // F: 4+ players, 1 upper + 1 lower  (TODO: verify with physical tiles)
        { 6, 3, 2, 0, 0 }, // G: 3+ players, 2 upper            (TODO: verify with physical tiles)
    };

    // ── Dashboard factory ─────────────────────────────────────────────────

    /**
     * Builds a fully initialised {@link Dashboard} for the given player count.
     * Rows and decks are empty; the caller (PreparationController) fills them.
     */
    public static Dashboard create(int playerCount) {
        List<PositionCard> leaderboard    = buildLeaderboard(playerCount);
        List<OfferCard>    offerCards     = buildOfferTrace(playerCount);
        OfferTrace         offerTrace     = new OfferTrace(offerCards);
        List<Card>         upperRow       = new ArrayList<>();
        List<Card>         lowerRow       = new ArrayList<>();
        List<Card>         tribalDeque    = new ArrayList<>();
        List<BuildingCard> buildingDeque  = new ArrayList<>();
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
     * Builds the turn-order tile for {@code playerCount} players.
     *
     * Slot bonuses confirmed by rulebook example (5-player):
     * Giallo → slot 1 → +3 food; Rosso → slot 2 → +1 food; last slot → malus.
     *
     * BUG FIX: previous code had slot 0 = +1 food (wrong) and wrong malus logic.
     */
    public static List<PositionCard> buildLeaderboard(int playerCount) {
        List<PositionCard> deck = new ArrayList<>();
        for (int i = 0; i < playerCount; i++) {
            deck.add(createPositionCard(i, playerCount));
        }
        return deck;
    }

    private static PositionCard createPositionCard(int index, int total) {
        if (index == 0) {
            return new PositionCard(3, 0, null);   // first: +3 food (confirmed by example)
        } else if (index == 1) {
            return new PositionCard(1, 0, null);   // second: +1 food (confirmed by example)
        } else if (index == total - 1) {
            return new PositionCard(0, -2, null);  // last: malus −2 (pay 1 food or lose 2 PP)
        } else {
            return new PositionCard(0, 0, null);   // middle: no bonus
        }
    }

    // ── Offer track ────────────────────────────────────────────────────────

    /**
     * Builds the offer track for {@code playerCount} players.
     * Tiles are filtered by minimum player count and ordered A–G (letterOrder ascending).
     *
     * BUG FIX: previous code put turn-order-tile food bonuses (1, 2) on OfferCards by mistake.
     * Only tile A has food (3) as its action; all others have foodAction = 0.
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
                slots.add(new OfferCard(null, foodAction, letterOrder,
                                        picksFromLower, picksFromUpper));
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
