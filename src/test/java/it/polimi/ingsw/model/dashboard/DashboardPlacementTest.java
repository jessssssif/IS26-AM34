package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.character.Hunter;

import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DashboardPlacementTest {

    private Dashboard dashboard;
    private OfferCard tileB;
    private OfferCard tileC;
    private Player red;
    private Player blue;

    @BeforeEach
    void setUp() {
        tileB = new OfferCard(null, 0, 1, 1, 0);
        tileC = new OfferCard(null, 0, 2, 0, 1);
        OfferTrace trace = new OfferTrace(List.of(tileB, tileC));

        List<PositionCard> leaderboard = new ArrayList<>();
        leaderboard.add(new PositionCard(2, 0, null));
        leaderboard.add(new PositionCard(0, -2, null));

        dashboard = new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace, leaderboard,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        red  = new Player("red",  Color.RED);
        blue = new Player("blue", Color.BLUE);
        red.setColor(Color.RED);
        blue.setColor(Color.BLUE);
        dashboard.initializeTurnOrderTile(List.of(red, blue));
    }

    // ── placeTotem / isOfferCardFree ──────────────────────────────────────────

    @Test
    void tileFreeBeforePlacement() {
        assertTrue(dashboard.isOfferCardFree(tileB));
    }

    @Test
    void tileOccupiedAfterPlacement() {
        dashboard.placeTotem(red, tileB);
        assertFalse(dashboard.isOfferCardFree(tileB));
    }

    @Test
    void getOfferCardForPlayerReturnsCorrectTile() {
        dashboard.placeTotem(red, tileB);
        assertEquals(tileB, dashboard.getOfferCardForPlayer(red));
    }

    @Test
    void getOfferCardForPlayerReturnsNullWhenNotPlaced() {
        assertNull(dashboard.getOfferCardForPlayer(red));
    }

    @Test
    void placingOnOccupiedTileHasNoEffect() {
        dashboard.placeTotem(red, tileB);
        dashboard.placeTotem(blue, tileB); // should be silently rejected
        assertEquals(Color.RED, tileB.getColor()); // still red
        assertNull(dashboard.getOfferCardForPlayer(blue)); // blue not placed
    }

    // ── discardLowerRow ───────────────────────────────────────────────────────

    @Test
    void discardLowerRowClearsAllCards() {
        Card c1 = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        Card c2 = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        dashboard.getLowerRow(); // ensure immutable view
        dashboard.getDeque().add(c1);
        dashboard.getDeque().add(c2);
        dashboard.refillLowerRow(1); // fills with 2 cards (1 player + 1)

        assertEquals(2, dashboard.getLowerRow().size());
        dashboard.discardLowerRow();
        assertTrue(dashboard.getLowerRow().isEmpty());
    }

    // ── moveUpperToLower ──────────────────────────────────────────────────────

    @Test
    void moveUpperToLowerTransfersCardsWhenLowerIsEmpty() {
        Card c = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        dashboard.getUpperRow().add(c);

        dashboard.moveUpperToLower();

        assertTrue(dashboard.getUpperRow().isEmpty());
        assertEquals(1, dashboard.getLowerRow().size());
        assertSame(c, dashboard.getLowerRow().get(0));
    }

    @Test
    void moveUpperToLowerDoesNothingWhenLowerIsNotEmpty() {
        Card upper = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        Card lower = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        dashboard.getUpperRow().add(upper);
        dashboard.getDeque().add(lower);
        dashboard.refillLowerRow(0); // fill lower with 1 card

        int lowerSizeBefore = dashboard.getLowerRow().size();
        dashboard.moveUpperToLower();
        // Lower was not empty so move should not happen
        assertEquals(lowerSizeBefore, dashboard.getLowerRow().size());
        assertFalse(dashboard.getUpperRow().isEmpty());
    }

    // ── getPlayersInTurnOrder ─────────────────────────────────────────────────

    @Test
    void turnOrderReflectsLeaderboardSlots() {
        List<Player> order = dashboard.getPlayersInTurnOrder(List.of(red, blue));
        assertEquals(red,  order.get(0));
        assertEquals(blue, order.get(1));
    }

    @Test
    void turnOrderExcludesUnplacedSlots() {
        // Only red is in leaderboard; blue not yet assigned
        leaderboard_clearBlue();
        List<Player> order = dashboard.getPlayersInTurnOrder(List.of(red, blue));
        assertEquals(1, order.size());
        assertEquals(red, order.get(0));
    }

    // Helper: manually clear blue's leaderboard slot
    private void leaderboard_clearBlue() {
        for (PositionCard slot : dashboard.getLeaderboard()) {
            if (slot.getColor() == Color.BLUE) slot.setColor(null);
        }
    }
}
