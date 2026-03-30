package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.cards.events.Hunt;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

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

    @Test
    void freshDashboardHasEmptyDeck() {
        Dashboard d = emptyDashboard();
        assertTrue(d.isDeckEmpty());
    }

    @Test
    void isDeckEmptyFalseWhenCardsPresent() {
        Dashboard d = emptyDashboard();
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        assertFalse(d.isDeckEmpty());
    }

    // ── refillLowerRow ────────────────────────────────────────────────────────

    @Test
    void refillLowerRowDrawsPlayersPlusOne() {
        Dashboard d = emptyDashboard();
        for (int i = 0; i < 10; i++)
            d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));

        d.refillLowerRow(2); // should draw 2+1=3 cards
        assertEquals(3, d.getLowerRow().size());
    }

    @Test
    void refillLowerRowMovesEventsToUpperRow() {
        Dashboard d = emptyDashboard();
        d.getDeque().add(new Hunt(Era.I, CardType.EVENT,EventCardType.HUNT, 1)); // event
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));

        d.refillLowerRow(1); // needs 2 cards in lower
        assertEquals(2, d.getLowerRow().size()); // 2 characters in lower
        assertEquals(1, d.getUpperRow().size()); // event moved to upper
    }

    @Test
    void refillLowerRowDoesNotOverfillWhenDeckShort() {
        Dashboard d = emptyDashboard();
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        d.refillLowerRow(5); // needs 6 cards but only 1 available
        assertEquals(1, d.getLowerRow().size());
    }

    // ── refillUpperRow ────────────────────────────────────────────────────────

    @Test
    void refillUpperRowDrawsPlayersPlusFour() {
        Dashboard d = emptyDashboard();
        for (int i = 0; i < 10; i++)
            d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));

        d.refillUpperRow(2); // should draw 2+4=6 cards
        assertEquals(6, d.getUpperRow().size());
    }

    @Test
    void refillUpperRowPlacesEventsFirst() {
        Dashboard d = emptyDashboard();
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        d.getDeque().add(new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1));
        d.getDeque().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));

        d.refillUpperRow(0); // needs 0+4=4 cards — only 3 available
        assertEquals(3, d.getUpperRow().size());
        // Event card should be present somewhere in the upper row
        assertTrue(d.getUpperRow().stream().anyMatch(c -> c.isEventCard()));
    }

    // ── removeCard ────────────────────────────────────────────────────────────

    @Test
    void removeCardFromUpperRowDecreasesUpperRowSize() {
        Dashboard d = emptyDashboard();
        Card card = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        d.getUpperRow().add(card);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        d.placeTotem(p, d.getOfferTrace().getOfferCards().get(0));

        d.removeCard(card, p, true);
        assertTrue(d.getUpperRow().isEmpty());
    }

    @Test
    void removeCardFromLowerRowDecreasesLowerRowSize() {
        Dashboard d = emptyDashboard();
        Card card = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        d.getDeque().add(card);
        d.refillLowerRow(0); // draws 1 card

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        d.placeTotem(p, d.getOfferTrace().getOfferCards().get(0));

        d.removeCard(card, p, false);
        assertTrue(d.getLowerRow().isEmpty());
    }

    // ── getPlayersInOfferOrder ────────────────────────────────────────────────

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

    @Test
    void currentEraBasedOnHighestEraCardInUpperRow() {
        Dashboard d = emptyDashboard();
        d.getUpperRow().add(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        d.getUpperRow().add(new Hunter(Era.II, CardType.CHARACTER,  CharacterType.HUNTER, 2, false));
        assertEquals(Era.II, d.getCurrentEra());
    }

    @Test
    void currentEraIsEra1WhenUpperRowEmpty() {
        Dashboard d = emptyDashboard();
        assertEquals(Era.I, d.getCurrentEra());
    }

    // ── Fine del round — righe (regolamento pag.6, passi 2-4) ────────────────

    @Test
    void discardLowerRowRemovesAllCharactersAndEvents() {
        Dashboard d = emptyDashboard();
        d.getLowerRow().add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        d.getLowerRow().add(new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1));

        d.discardLowerRow();

        assertTrue(d.getLowerRow().isEmpty());
    }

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

        d.moveUpperToLower();

        assertTrue(d.getLowerRow().contains(character), "Character must move to lower row");
        assertFalse(d.getUpperRow().contains(character), "Character must leave upper row");
        assertTrue(d.getUpperRowTotal().contains(building), "Building must stay in upper building row");
    }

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

        d.discardLowerRow();
        d.moveUpperToLower();
        d.refillUpperRow(0); // 0+4=4 target, only 1 card in deck

        assertFalse(d.getLowerRow().contains(lowerOld), "Old lower card must be discarded");
        assertTrue(d.getLowerRow().contains(upperOld),  "Old upper card must now be in lower");
        assertTrue(d.getUpperRow().contains(deckNew),   "New deck card must fill upper");
    }
}