package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.buildings.TotemBonus;
import it.polimi.ingsw.game.model.cards.character.Inventor;
import it.polimi.ingsw.game.model.enums.*;
import it.polimi.ingsw.game.utility.factory.DashboardFactory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 *
 * Unit tests for core dashboard operations and offer card flow in the game.
 * This class checks the correct behavior of:
 * 1. Refreshing pickable cards in the dashboard (upper vs lower row distinction).
 * 2. OfferCard creation and wiring by the OfferFactory, including food allocation
 *    and pick counts from upper and lower rows.
 *
 *
 * Tested Dashboard methods:
 * - {@link Dashboard#getUpperRowTotal()}
 * - {@link Dashboard#getLowerRowTotal()}
 * - {@link Dashboard#refreshPickableCards(Player, OfferCard)}
 *
 * Tested Factory methods:
 * - {@link DashboardFactory#create(int)}
 * - {@link DashboardFactory#buildOfferTrace(int)}
 */




class DashboardCoreFlowTest {



    /**
     * Test the Dashboard for the refreshPickableCards method using a mock listener.
     * Covers both overloads:
     * - refreshPickableCards(Player, int, int)
     * - refreshPickableCards(Player, OfferCard)
     */

    @Test
    void testRefreshPickableCardsWithMockListener() {
        DashBoardListener listener = mock(DashBoardListener.class);
        Dashboard dashboard = DashboardFactory.create(2);
        dashboard.setListener(listener);

        Player p = new Player("A", Color.BLUE);

        // ── Configuro le carte ──
        Card upper1 = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card upper2 = new Artist(Era.II, CardType.CHARACTER, CharacterType.ARTIST, 1);
        Card upper3 = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, true) {
            @Override
            public boolean isPickable(Player p) { return false; }
        };
        dashboard.getUpperRow().addAll(List.of(upper1, upper2, upper3));

        Card lower1 = new Inventor(Era.III, CardType.CHARACTER, CharacterType.INVENTOR, 3, InventorIcon.BOAT);
        Card lower2 = new Inventor(Era.II, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOAT) {
            @Override public boolean isPickable(Player p) { return false; }
        };
        dashboard.getLowerRow().addAll(List.of(lower1, lower2));

        // ── Caso 1: picks = 2 upper, 1 lower ──
        dashboard.refreshPickableCards(p, 2, 1);

        verify(listener).onRefreshPickableCard(argThat(list -> list.containsAll(List.of(upper1, upper2)) && list.size() == 2),
                argThat(list -> list.contains(lower1) && list.size() == 1));

        // ── Caso 2: picks = 0 → nessuna carta pickable ──
        dashboard.refreshPickableCards(p, 0, 0);
        verify(listener, atLeastOnce()).onRefreshPickableCard(eq(List.of()), eq(List.of()));

        // ── Caso 3: overload con OfferCard ──
        OfferCard offer = new OfferCard(Color.BLUE, 0, 1, 1, 2); // upper=2, lower=1
        dashboard.refreshPickableCards(p, offer);

        verify(listener, atLeastOnce()).onRefreshPickableCard(argThat(list -> list.containsAll(List.of(upper1, upper2)) && list.size() == 2),
                argThat(list -> list.contains(lower1) && list.size() == 1));

        // ── Caso 4: OfferCard null → non deve lanciare eccezioni ──
        assertDoesNotThrow(() -> dashboard.refreshPickableCards(p, (OfferCard) null));
        verify(listener, atLeastOnce()).onRefreshPickableCard(eq(List.of()), eq(List.of()));
    }







    /**
     * Verifies that cards added to the upper row are correctly marked as pickable
     * and visible in the upper row total, while the lower row remains empty if not populated.
     *
     * Tested Dashboard methods:
     * - {@link Dashboard#getUpperRowTotal()}
     * - {@link Dashboard#getLowerRowTotal()}
     */


    @Test
    void refreshPickableCardsMarksUpper() {
        Dashboard dashboard = DashboardFactory.create(2);
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);

        Card upperCharacter = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        dashboard.getUpperRow().add(upperCharacter);

        assertTrue(dashboard.getUpperRowTotal().contains(upperCharacter));
        assertTrue(dashboard.getLowerRowTotal().isEmpty());
    }



    /**
     * Verifies that OfferFactory correctly initializes OfferCards:
     * - Food allocation per tile.
     * - Picks count from upper and lower rows.
     * - CardChoice flags (UP/DOWN) based on tile position.
     *
     * Tested Factory methods:
     * - {@link DashboardFactory#buildOfferTrace(int)}
     */




    @Test
    void offerFactoryWiresFoodAndPickCounts() {
        List<OfferCard> offers = DashboardFactory.buildOfferTrace(5);

        OfferCard tileA = offers.stream().filter(o -> o.getLetterOrder() == 0).findFirst().orElseThrow();
        OfferCard tileB = offers.stream().filter(o -> o.getLetterOrder() == 1).findFirst().orElseThrow();
        OfferCard tileE = offers.stream().filter(o -> o.getLetterOrder() == 4).findFirst().orElseThrow();

        assertEquals(3, tileA.getFood());
        assertEquals(0, tileA.getTotalPicks());
        assertEquals(0, tileB.getFood());
        assertEquals(1, tileB.getPicksFromLower());
        assertEquals(1, tileE.getPicksFromUpper());
        assertEquals(1, tileE.getPicksFromLower());
        assertFalse(tileA.getChoice().contains(CardChoice.UP));
        assertTrue(tileE.getChoice().contains(CardChoice.UP));
        assertTrue(tileE.getChoice().contains(CardChoice.DOWN));
    }

}