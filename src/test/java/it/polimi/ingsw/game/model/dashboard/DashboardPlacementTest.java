package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.character.Hunter;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Test class for player placement and offer track interactions in {@link Dashboard}.
 * Verifies methods such as:
 * - {@link Dashboard#placeTotem(Player, OfferCard)}
 * - {@link Dashboard#isOfferCardFree(OfferCard)}
 * - {@link Dashboard#getOfferCardForPlayer(Player)}
 * - {@link Dashboard#discardLowerRow()}
 * - {@link Dashboard#moveUpperToLower()}
 * - {@link Dashboard#getPlayersInTurnOrder(List)}
 *
 * These tests ensure correct totem placement, offer tile occupancy, card row management,
 * and leaderboard turn order.
 */

class DashboardPlacementTest {
    private Dashboard dashboard;
    private OfferCard tileB;
    private Player red;
    private Player blue;

    @BeforeEach
    void setUp() {
        tileB = new OfferCard(null, 0, 1, 1, 0);
        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1);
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

    /**
     * Checks that an offer tile is free before any player places a totem on it.
     */
    @Test
    void tileFreeBeforePlacement() {
        assertTrue(dashboard.isOfferCardFree(tileB));
    }

    /**
     * Checks that an offer tile is free before any player places a totem on it.
     */

    @Test
    void tileOccupiedAfterPlacement() {
        DashBoardListener listener = mock(DashBoardListener.class);
        dashboard.setListener(listener);
        dashboard.placeTotem(red, tileB);
        assertFalse(dashboard.isOfferCardFree(tileB));

        verify(listener, times(1)).onTotemPlaced(red, tileB);
    }

    /**
     * Verifies that placing a totem on a free offer tile sets the player's color
     * on the tile and marks it as occupied.
     */

    @Test
    void placeTotemOnFreeTileWorksCorrectly() {
        OfferCard freeTile = new OfferCard(null, 0, 0, 1, 1);
        OfferTrace trace = new OfferTrace(List.of(freeTile));
        List<PositionCard> leaderboard = new ArrayList<>();
        leaderboard.add(new PositionCard(0, 0, null));

        Dashboard d = new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace, leaderboard,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
        Player player = new Player("A", Color.RED);
        player.setColor(Color.RED);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        assertTrue(d.isOfferCardFree(freeTile)); // initially be free
        d.placeTotem(player, freeTile); // Player on the tile
        verify(listener).onTotemPlaced(player, freeTile);
        assertEquals(Color.RED, freeTile.getColor()); // tile color = player color
        assertFalse(d.isOfferCardFree(freeTile)); // tile occupied
        assertEquals(freeTile, d.getOfferCardForPlayer(player));
    }



    /**
     * Ensures {@link Dashboard#getOfferCardForPlayer(Player)} returns the correct offer tile
     * for a player who has placed their totem.
     */

    @Test
    void getOfferCardForPlayerReturnsCorrectTile() {
        dashboard.placeTotem(red, tileB);
        assertEquals(tileB, dashboard.getOfferCardForPlayer(red));
    }


    /**
     * Ensures {@link Dashboard#getOfferCardForPlayer(Player)} returns null
     * for a player who has not placed a totem.
     */

    @Test
    void getOfferCardForPlayerReturnsNullWhenNotPlaced() {
        assertNull(dashboard.getOfferCardForPlayer(red));
    }


    /**
     * Checks that placing a totem on an already occupied tile has no effect.
     */

    @Test
    void placingOnOccupiedTileHasNoEffect() {
        DashBoardListener listener = mock(DashBoardListener.class);
        dashboard.setListener(listener);
        dashboard.placeTotem(red, tileB);
        dashboard.placeTotem(blue, tileB); // should be silently rejected
        assertEquals(Color.RED, tileB.getColor()); // still red
        assertNull(dashboard.getOfferCardForPlayer(blue)); // blue not placed

        verify(listener, times(1)).onTotemPlaced(red, tileB);
        verify(listener, never()).onTotemPlaced(blue, tileB); // never call for blue
    }

    // ── discardLowerRow ───────────────────────────────────────────────────────


    /**
     * Ensures {@link Dashboard#discardLowerRow()} removes all cards from the lower row.
     */

    @Test
    void discardLowerRowClearsAllCards() {
        DashBoardListener listener = mock(DashBoardListener.class);
        dashboard.setListener(listener);
        Card c1 = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        Card c2 = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        dashboard.getDeque().add(c1);
        dashboard.getDeque().add(c2);
        dashboard.refillLowerRow(1); // fills with 2 cards (1 player + 1)

        assertEquals(2, dashboard.getLowerRow().size());
        dashboard.discardLowerRow();
        assertTrue(dashboard.getLowerRow().isEmpty());

        verify(listener).onLowerRowDiscarded(anyList());
    }

    // ── moveUpperToLower ──────────────────────────────────────────────────────



    /**
     * Ensures {@link Dashboard#moveUpperToLower()} transfers cards from the upper row to
     * the lower row only when the lower row is empty.
     */



    @Test
    void moveUpperToLowerTransfersCardsWhenLowerIsEmpty() {
        DashBoardListener listener = mock(DashBoardListener.class);
        dashboard.setListener(listener);
        Card c = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        dashboard.getUpperRow().add(c);

        dashboard.moveUpperToLower();

        assertTrue(dashboard.getUpperRow().isEmpty());
        assertEquals(1, dashboard.getLowerRow().size());
        assertSame(c, dashboard.getLowerRow().get(0));

        verify(listener).onUpperRowMovedToLower(anyList());
    }


    /**
     * Ensures {@link Dashboard#moveUpperToLower()} does nothing if the lower row is not empty.
     */

    @Test
    void moveUpperToLowerDoesNothingWhenLowerIsNotEmpty() {
        DashBoardListener listener = mock(DashBoardListener.class);
        dashboard.setListener(listener);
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

        verify(listener, never()).onUpperRowMovedToLower(anyList());
    }


    /**
     * Verifies that moveUpperToLower() does nothing when the upper row is empty.
     */
    @Test
    void moveUpperToLowerUpperRowEmptyDoesNothing() {

        List<Card> upperRowEmpty = new ArrayList<>();
        List<Card> lowerRowEmpty = new ArrayList<>();

        Dashboard d = new Dashboard(
                upperRowEmpty,
                lowerRowEmpty,
                null,
                new ArrayList<>(),
                new ArrayList<>(),
                new ArrayList<>(),
                null,
                new ArrayList<>(),
                new ArrayList<>(),
                Era.I
        );

        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);


        //Attempt to move upper to lower
        d.moveUpperToLower();

        assertTrue(d.getUpperRow().isEmpty(), "Upper row remains empty / La riga superiore resta vuota");
        assertTrue(d.getLowerRow().isEmpty(), "Lower row remains empty / La riga inferiore resta vuota");

        verify(listener, never()).onUpperRowMovedToLower(anyList());
    }


    // ── getPlayersInTurnOrder ─────────────────────────────────────────────────



    /**
     * Checks that {@link Dashboard#getPlayersInTurnOrder(List)} returns players
     * ordered according to the leaderboard slots.
     */
    @Test
    void turnOrderReflectsLeaderboardSlots() {
        List<Player> order = dashboard.getPlayersInTurnOrder(List.of(red, blue));
        assertEquals(red,  order.get(0));
        assertEquals(blue, order.get(1));
    }


    /**
     * Ensures unplaced leaderboard slots are excluded from the turn order.
     */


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
