package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.cards.buildings.DiscoutSustentance;
import it.polimi.ingsw.game.model.cards.buildings.HuntBoost;
import it.polimi.ingsw.game.model.cards.buildings.PaintingBoost;
import it.polimi.ingsw.game.model.cards.buildings.RitualShield;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.character.Inventor;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.cards.events.Sustentance;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the {@link Dashboard} class focusing on deck and row management.
 * These tests ensure that the {@code Dashboard} behaves correctly according to the game rules
 *  of Cranio Mesos when interacting with cards, building decks, and player positions.
 *
 * This test class verifies core dashboard functionalities, including:
 *   <li>Deck emptiness checks</li>
 *   <li>Refilling upper and lower rows</li>
 *   <li>Card removal from rows</li>
 *   <li>Player turn order based on offer track positions</li>
 *   <li>Era calculation from upper row cards</li>
 *   <li>End-of-round row rotation and discarding</li>
 */


class DashboardDeckTest {
    private static Dashboard emptyDashboard() {
        OfferTrace trace = new OfferTrace(List.of(
                new OfferCard(null, 0, 1, 1, 0),
                new OfferCard(null, 0, 2, 0, 1)
        ));
        return new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace,
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                null, new ArrayList<>(), new ArrayList<>(), Era.I
        );
    }

    // ── isDeckEmpty ───────────────────────────────────────────────────────────

    /**
     * Tests that a newly created dashboard has an empty deck.
     */

    @Test
    void freshDashboardHasEmptyDeck() {
        Dashboard d = emptyDashboard();
        assertTrue(d.isDeckEmpty());
    }

    /**
     * Tests that the deck is not empty after adding a card.
     */

    @Test
    void isDeckEmptyFalseWhenCardsPresent() {
        Dashboard d = emptyDashboard();
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        assertFalse(d.isDeckEmpty());
    }
// ── setDecks ────────────────────────────────────────────────────────
    /**
     * Tests the behavior of {@link Dashboard#setTribalDeck(List)}.
     *
     * CASE 1: the initial deque is empty → it must be filled with the new cards.
     * CASE 2: the deque already contains cards → it must be overwritten with the new cards.
     */
    @Test
    void testSetTribalDeck() {

        Dashboard d = emptyDashboard();
        // Creo un deck fittizio con 5 carte (3 Character + 2 Event)
        List<Card> newDeck = new ArrayList<>();
        newDeck.add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 1, true));
        newDeck.add(new Artist(Era.II, CardType.CHARACTER, CharacterType.ARTIST, 1));
        newDeck.add(new Inventor(Era.III, CardType.CHARACTER, CharacterType.INVENTOR, 1, InventorIcon.BOAT));
        newDeck.add(new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1));
        newDeck.add(new Sustentance(Era.X, CardType.EVENT, EventCardType.SUSTENANCE, -2));


        //Case 1 : initially empty deque
        assertTrue(d.getDeque().isEmpty(), "Deque should be empty initially");
        d.setTribalDeck(newDeck);

        List<Card> deque = d.getDeque();
        assertEquals(5, deque.size(), "Deque should contain all 5 new cards");
        assertTrue(deque.containsAll(newDeck), "Deque must contain all new cards");


        // CASE 2: deque already populated → overwrite
        List<Card> replacementDeck = new ArrayList<>();
        replacementDeck.add(new Constructor(Era.II, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 0, -2, 4));
        d.setTribalDeck(replacementDeck);

        // Ora il deque deve contenere solo la nuova carta
        deque = d.getDeque();
        assertEquals(1, deque.size(), "Deque should contain only the replacement card");

        CharacterCard cardInDeque = (CharacterCard) d.getDeque().get(0);
        assertEquals(CharacterType.CONSTRUCTOR, cardInDeque.getCharacterType(), "The card must be the Constructor");
    }



    /**
     * Tests the behavior of {@link Dashboard#setBuildingDecks(Map)}.
     *
     * Orders buildings by Era:
     * - The upper row (upperBuildingCard) is filled with the first Era.
     * - The lower row (lowerBuildingCard) remains empty.
     * - Remaining buildings are placed into the building deque (buildingDeque).
     */
    @Test
    void testSetBuildingDecks() {
        Dashboard d = emptyDashboard();
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        // --- Creo deck per ogni Era ---
            BuildingCard b1 = new DiscoutSustentance(Era.I,CardType.BUILDING, BuildingName.DISCOUNT_SUSTENTANCE, 3, character -> character.getCharacterType() == CharacterType.INVENTOR);
            BuildingCard b2 = new HuntBoost(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 2);
            BuildingCard b3 = new RitualShield(Era.II, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
            BuildingCard b4 = new PaintingBoost(Era.III, CardType.BUILDING, BuildingName.PAINTING_BOOST, 2);

            Map<Era, List<BuildingCard>> decks = Map.of(
                    Era.I, List.of(b1, b2),
                    Era.II, List.of(b3),
                    Era.III, List.of(b4)
            );


            d.setBuildingDecks(decks);

            assertEquals(2, d.getUpperBuildingCard().size(), "upperBuildingCard contains only Era I");
            assertTrue(d.getUpperBuildingCard().containsAll(List.of(b1, b2)));

            assertEquals(2, d.getBuildingDeque().size(), "buildingDeque contains Era II e III");
            assertTrue(d.getBuildingDeque().containsAll(List.of(b3, b4)));

            // lowerBuildingCard rimane vuoto
            assertEquals(0, d.getLowerBuildingCard().size(), "lowerBuildingCard is ");

            verify(listener).onUpperRowRefilled(anyList());


    }




    // ── refillLowerRow ────────────────────────────────────────────────────────

    /**
     * Tests that {@link Dashboard#refillLowerRow(int)} draws (numPlayers + 1) cards.
     */

    @Test
    void refillLowerRowDrawsPlayersPlusOne() {
        Dashboard d = emptyDashboard();
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        for (int i = 0; i < 10; i++)
            d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));

        d.refillLowerRow(2); // should draw 2+1=3 cards
        assertEquals(3, d.getLowerRow().size());

        verify(listener).onLowerRowRefilled(anyList());

    }

    /**
     * Tests that event cards drawn for the lower row are moved to the upper row.
     */

    @Test
    void refillLowerRowMovesEventsToUpperRow() {
        Dashboard d = emptyDashboard();
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        d.getDeque().add(new Hunt(Era.I, CardType.EVENT,EventCardType.HUNT, 1)); // event
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));

        d.refillLowerRow(1); // needs 2 cards in lower
        assertEquals(2, d.getLowerRow().size()); // 2 characters in lower
        assertEquals(1, d.getUpperRow().size()); // event moved to upper

        // Listener
        verify(listener, atLeastOnce()).onUpperRowRefilled(anyList());
        verify(listener).onLowerRowRefilled(anyList());

    }

    /**
     * Tests that {@link Dashboard#refillLowerRow(int)} does not overfill
     * when the deck has fewer cards than needed.
     */

    @Test
    void refillLowerRowDoesNotOverfillWhenDeckShort() {
        Dashboard d = emptyDashboard();
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        d.refillLowerRow(5); // needs 6 cards but only 1 available
        assertEquals(1, d.getLowerRow().size());

        verify(listener, times(1)).onLowerRowRefilled(anyList());
    }

    // ── refillUpperRow ────────────────────────────────────────────────────────


    /**
     * Tests that {@link Dashboard#refillUpperRow(int)} draws (numPlayers + 4) cards.
     */

    @Test
    void refillUpperRowDrawsPlayersPlusFour() {
        Dashboard d = emptyDashboard();
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        for (int i = 0; i < 10; i++)
            d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));

        d.refillUpperRow(2); // should draw 2+4=6 cards
        assertEquals(6, d.getUpperRow().size());

        // Listener
        verify(listener).onUpperRowRefilled(anyList());

    }


    /**
     * Verifies that refillUpperRow stops adding cards when the deck becomes empty,
     * even if the upper row has not reached the required size (numPlayers + 4).
     */
    @Test
    void refillUpperRowStopsWhenDeckIsEmpty() {
        Dashboard d = emptyDashboard();
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.PICKER, 3, false));
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 3, false));
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 3, false));


        // numPlayers = 3 → target would be 7 cards, but deck has only 3
        d.refillUpperRow(3);
        // It should stop at 3 (deck empty), not try to reach 7
        assertEquals(3, d.getUpperRow().size());
        assertTrue(d.getDeque().isEmpty());  // Deck must be empty

        verify(listener).onUpperRowRefilled(anyList());

    }


    // ── refillUpperRow: upper row has existing events ───────────────────────────
    /**
     * Tests that refillUpperRow adds new cards without exceeding numPlayers + 4
     * total, keeping existing event cards in the upper row. Listener is notified for new cards.
     */

    @Test
    void refillUpperRowIfExistingEvents() {
        // Upper row already has 2 events
        List<Card> upperRow = new ArrayList<>();
        upperRow.add(new Hunt(Era.I, CardType.EVENT,EventCardType.HUNT, 1));
        upperRow.add(new Hunt(Era.I, CardType.EVENT,EventCardType.SUSTENANCE, 1));


        Dashboard d = new Dashboard(
                upperRow, new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                null , new ArrayList<>(), new ArrayList<>(), Era.I
        );

        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);


        // Add 5 cards to deck
        for (int i = 0; i < 5; i++) {
            d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        }

        d.refillUpperRow(2); // numPlayers=2 → max total 6 cards

        // Upper row: 2 existing events + 4 new cards = max allowed
        assertEquals(6, d.getUpperRow().size(), "Upper row capped at numPlayers+4 / Riga superiore limitata a numPlayers+4");

        // Ensure events remain
        assertTrue(d.getUpperRow().stream().filter(Card::isEventCard).count() == 2, "Existing events preserved / Eventi esistenti preservati");

        verify(listener, times(1)).onUpperRowRefilled(anyList());
    }



    /**
     * Tests that event cards are placed first in the upper row during refill.
     */

    @Test
    void refillUpperRowPlacesEventsFirst() {
        Dashboard d = emptyDashboard();

        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        d.getDeque().add(new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1));
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));

        d.refillUpperRow(0); // needs 0+4=4 cards — only 3 available
        assertEquals(3, d.getUpperRow().size());
        // Event card should be present somewhere in the upper row
        assertTrue(d.getUpperRow().stream().anyMatch(Card::isEventCard));
    }

    // ── removeCard ────────────────────────────────────────────────────────────


    /**
     * Tests that removing a card from the upper row decreases its size.
     */

    @Test
    void removeCardFromUpperRowDecreasesUpperRowSize() {
        Dashboard d = emptyDashboard();
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);


        Card card = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        d.getUpperRow().add(card);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        d.placeTotem(p, d.getOfferTrace().getOfferCards().get(0));

        d.removeCard(card, p, true);
        assertTrue(d.getUpperRow().isEmpty());

        verify(listener).onCardRemovedFromUpper(card);
    }


    /**
     * Tests that removing a card from the lower row decreases its size.
     */

    @Test
    void removeCardFromLowerRowDecreasesLowerRowSize() {
        Dashboard d = emptyDashboard();
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        Card card = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        d.getDeque().add(card);
        d.refillLowerRow(0); // draws 1 card

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        d.placeTotem(p, d.getOfferTrace().getOfferCards().get(0));

        d.removeCard(card, p, false);
        assertTrue(d.getLowerRow().isEmpty());

        verify(listener).onCardRemovedFromLower(card);
    }

    // ── getPlayersInOfferOrder ────────────────────────────────────────────────

    /**
     * Tests that {@link Dashboard#getPlayersInOfferOrder(List)} returns players
     * in the correct order based on their totem positions on the offer track.
     */

    @Test
    void offerOrderMatchesTotemPositions() {
        OfferCard tileB = new OfferCard(null, 0, 1, 1, 0);
        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1);
        OfferTrace trace = new OfferTrace(List.of(tileB, tileC));
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(2, 0, null));
        lb.add(new PositionCard(0, -2, null));

        Dashboard d = new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace, lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player red  = new Player("r", Color.RED);
        Player blue = new Player("b", Color.BLUE);
        red.setColor(Color.RED);
        blue.setColor(Color.BLUE);
        d.initializeTurnOrderTile(List.of(red, blue));

        d.placeTotem(blue, tileB); // blue first (leftmost)
        d.placeTotem(red,  tileC); // red second

        List<Player> order = d.getPlayersInOfferOrder(List.of(red, blue));
        assertEquals(blue, order.get(0));
        assertEquals(red,  order.get(1));
    }

    /**
     * Tests that players who have not placed a totem are excluded from the offer order.
     */

    @Test
    void offerOrderExcludesPlayersWithNoTotemOnTrack() {
        OfferCard tileB = new OfferCard(null, 0, 1, 1, 0);
        OfferTrace trace = new OfferTrace(List.of(tileB));
        Dashboard d = new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace,
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                null, new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player red  = new Player("r", Color.RED);
        Player blue = new Player("b", Color.BLUE);
        red.setColor(Color.RED);
        blue.setColor(Color.BLUE);

        // Only red places
        d.placeTotem(red, tileB);

        List<Player> order = d.getPlayersInOfferOrder(List.of(red, blue));
        assertEquals(1, order.size());
        assertEquals(red, order.get(0));
    }

    // ── getCurrentEra ─────────────────────────────────────────────────────────


/**
 * Tests that {@link Dashboard#getCurrentEra()} correctly identifies
 * the highest era present in the upper row.
 */

    @Test
    void currentEraBasedOnHighestEraCardInUpperRow() {
        Dashboard d = emptyDashboard();
        d.getUpperRow().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        d.getUpperRow().add(new Hunter(Era.II, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        assertEquals(Era.II, d.getCurrentEra());
    }

    /**
     * Tests that {@link Dashboard#getCurrentEra()} defaults to Era I when upper row is empty.
     */

    @Test
    void currentEraIsEra1WhenUpperRowEmpty() {
        Dashboard d = emptyDashboard();
        assertEquals(Era.I, d.getCurrentEra());
    }

    // ── End-of-round — righe (regolamento pag.6, passi 2-4) ────────────────

    /**
     * Tests that {@link Dashboard#discardLowerRow()} removes all Character and Event cards
     * from the lower row.
     */


    @Test
    void discardLowerRowRemovesAllCharactersAndEvents() {
        Dashboard d = emptyDashboard();
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);
        d.getLowerRow().add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        d.getLowerRow().add(new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1));

        d.discardLowerRow();

        assertTrue(d.getLowerRow().isEmpty());
        verify(listener).onLowerRowDiscarded(anyList());
    }

    /**
     * Tests that lower building cards are not affected by {@link Dashboard#discardLowerRow()}.
     */

    @Test
    void discardLowerRowDoesNotAffectLowerBuildingRow() {
        // Buildings in lowerBuildingCard must survive discardLowerRow
        BuildingCard b = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 3);
        Dashboard d = new Dashboard(
                new ArrayList<>(),
                new ArrayList<>(List.of(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false))),
                new OfferTrace(List.of()), new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(),
                new ArrayList<>(List.of(b)),
                Era.I
        );

        d.discardLowerRow();

        assertTrue(d.getLowerRowTotal().contains(b), "Lower buildings must survive discardLowerRow");
    }


    /**
     * Tests that {@link Dashboard#moveUpperToLower()} moves Character cards from upper to lower row,
     * leaving Building cards in place.
     */

    @Test
    void moveUpperToLowerMovesCharactersLeavingBuildingsInPlace() {
        BuildingCard building = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 3);
        Card character = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);

        Dashboard d = new Dashboard(
                new ArrayList<>(List.of(character)),
                new ArrayList<>(),
                new OfferTrace(List.of()), new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(List.of(building)),
                new ArrayList<>(),
                Era.I
        );
        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        d.moveUpperToLower();

        assertTrue(d.getLowerRow().contains(character), "Character must move to lower row");
        assertFalse(d.getUpperRow().contains(character), "Character must leave upper row");
        assertTrue(d.getUpperRowTotal().contains(building), "Building must stay in upper building row");
        verify(listener).onUpperRowMovedToLower(anyList());
    }

    /**
     * Tests the full end-of-round rotation sequence: discard lower, move upper to lower, refill upper.
     */

    @Test
    void fullEndOfRoundRotatesRowsCorrectly() {
        // Lower: old character (will be discarded)
        // Upper: character from last round (will move to lower)
        // Deck: new card (will fill upper)
        Card lowerOld = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card upperOld = new Hunter(Era.II, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card deckNew  = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);

        Dashboard d = new Dashboard(
                new ArrayList<>(List.of(upperOld)),
                new ArrayList<>(List.of(lowerOld)),
                new OfferTrace(List.of()), new ArrayList<>(),
                new ArrayList<>(List.of(deckNew)), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        d.discardLowerRow();
        d.moveUpperToLower();
        d.refillUpperRow(0); // 0+4=4 target, only 1 card in deck

        assertFalse(d.getLowerRow().contains(lowerOld), "Old lower card must be discarded");
        assertTrue(d.getLowerRow().contains(upperOld),  "Old upper card must now be in lower");
        assertTrue(d.getUpperRow().contains(deckNew),   "New deck card must fill upper");

        verify(listener, times(1)).onLowerRowDiscarded(anyList());
        verify(listener, times(1)).onUpperRowMovedToLower(anyList());
        verify(listener, times(1)).onUpperRowRefilled(anyList());
    }
}