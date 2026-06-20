package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.listener.DashBoardListener;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.game.model.enums.*;
import it.polimi.ingsw.game.utility.factory.DashboardFactory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Verifies Dashboard.refreshPickableCards(player, remainingUpper, remainingLower).
 * Design contract:
 *  - CharacterCard.isPickable() is always true (no food cost at pick time).
 *    The remaining-picks gate is remainingPicks > 0 in refreshPickableCards().
 *  - BuildingCard.isPickable() checks food affordability.
 *  - EventCard.isPickable() is always false.
 */
class PickableRefreshTest {

    // ── Helpers ───────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private static List<Card>[] capture(Dashboard d, Player p, int remUpper, int remLower) {
        DashBoardListener mock = mock(DashBoardListener.class);
        d.addListener(mock);
        d.refreshPickableCards(p, remUpper, remLower);

        ArgumentCaptor<List<Card>> upperCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<Card>> lowerCaptor = ArgumentCaptor.forClass(List.class);
        verify(mock).onRefreshPickableCard(any(Player.class), eq(remUpper), eq(remLower),
                upperCaptor.capture(), lowerCaptor.capture());

        return new List[]{upperCaptor.getValue(), lowerCaptor.getValue()};
    }

    private Dashboard dashboardWith(List<Card> upper, List<Card> lower) {
        return new Dashboard(
                new ArrayList<>(upper), new ArrayList<>(lower),
                new OfferTrace(List.of()), new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
    }

    // ── Characters ────────────────────────────────────────────────────────────

    @Test
    void characterIsPickableWhenUpperPicksRemain() {
        Card hunter = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Dashboard d = dashboardWith(List.of(hunter), List.of());
        Player p = new Player("p", Color.RED);

        List<Card>[] rows = capture(d, p, 1, 0);

        assertTrue(rows[0].contains(hunter), "Character must be pickable with picks left");
    }

    @Test
    void characterNotPickableWhenNoUpperPicksRemain() {
        Card hunter = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Dashboard d = dashboardWith(List.of(hunter), List.of());
        Player p = new Player("p", Color.RED);

        List<Card>[] rows = capture(d, p, 0, 0);

        assertTrue(rows[0].isEmpty(), "Character must NOT appear when upper picks exhausted");
    }

    @Test
    void lowerCharPickableIfPicksRemain() {
        Card hunter = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Dashboard d = dashboardWith(List.of(), List.of(hunter));
        Player p = new Player("p", Color.RED);

        List<Card>[] withPicks = capture(d, p, 0, 1);
        List<Card>[] withoutPicks = capture(d, p, 0, 0);

        assertTrue(withPicks[1].contains(hunter), "Pickable with lower picks left");
        assertTrue(withoutPicks[1].isEmpty(), "Not pickable when lower picks exhausted");
    }

    // ── Buildings ─────────────────────────────────────────────────────────────

    @Test
    void affordableBuildingPickableIfPicks() {
        BuildingCard b = new BuildingCard(Era.I, CardType.BUILDING, BuildingCardType.RITUAL_SHIELD, 3);
        Dashboard d = dashboardWith(List.of(b), List.of());
        Player p = new Player("p", Color.RED);
        p.addFood(5);

        List<Card>[] rows = capture(d, p, 1, 0);

        assertTrue(rows[0].contains(b));
    }

    @Test
    void unaffordableBuildingHidesFromPickable() {
        BuildingCard b = new BuildingCard(Era.I, CardType.BUILDING, BuildingCardType.EXTRA_TURN, 5);
        Dashboard d = dashboardWith(List.of(b), List.of());
        Player p = new Player("p", Color.RED);
        p.addFood(2);

        List<Card>[] rows = capture(d, p, 1, 0);

        assertFalse(rows[0].contains(b), "Unaffordable building must never be pickable");
    }

    @Test
    void buildingUnaffordableAfterFoodSpent() {
        BuildingCard cheap = new BuildingCard(Era.I, CardType.BUILDING, BuildingCardType.RITUAL_SHIELD, 3);
        BuildingCard expensive = new BuildingCard(Era.I, CardType.BUILDING, BuildingCardType.EXTRA_TURN, 4);
        Dashboard d = dashboardWith(List.of(expensive), List.of());
        Player p = new Player("p", Color.RED);
        p.addFood(5);

        List<Card>[] before = capture(d, p, 1, 0);
        assertTrue(before[0].contains(expensive), "Affordable before purchase");

        p.addBuildingCard(cheap); // spends 3 food → 2 remaining
        List<Card>[] after = capture(d, p, 1, 0);
        assertFalse(after[0].contains(expensive), "Unaffordable after spending food");
    }

    // ── Events ────────────────────────────────────────────────────────────────

    @Test
    void eventCardsNeverPickableRegardlessOfPicks() {
        Card event = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);
        Dashboard d = dashboardWith(List.of(event), List.of());
        Player p = new Player("p", Color.RED);

        List<Card>[] rows = capture(d, p, 99, 99);

        assertFalse(rows[0].contains(event), "Event cards must never appear as pickable");
    }

    // ── Constructor discount ──────────────────────────────────────────────────

    @Test
    void discountUnlocksUnaffordableBuilding() {
        BuildingCard building = new BuildingCard(Era.I, CardType.BUILDING, BuildingCardType.EXTRA_TURN, 4);
        Dashboard d = dashboardWith(List.of(building), List.of());
        Player p = new Player("p", Color.RED);
        p.addFood(3); // building costs 4 → not affordable yet

        List<Card>[] before = capture(d, p, 1, 0);
        assertFalse(before[0].contains(building));

        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER,
                CharacterType.CONSTRUCTOR, 2, 2, 0)); // discount 2 → effective cost 2
        List<Card>[] after = capture(d, p, 1, 0);
        assertTrue(after[0].contains(building), "Building affordable after constructor discount");
    }

    // ── Mixed row ─────────────────────────────────────────────────────────────

    @Test
    void mixedRowShowsOnlyPickableSubset() {
        Card hunter = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card event = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);
        BuildingCard cheap = new BuildingCard(Era.I, CardType.BUILDING, BuildingCardType.RITUAL_SHIELD, 2);
        BuildingCard expensive = new BuildingCard(Era.I, CardType.BUILDING, BuildingCardType.EXTRA_TURN, 10);

        Dashboard d = dashboardWith(List.of(hunter, event, cheap, expensive), List.of());
        Player p = new Player("p", Color.RED);
        p.addFood(3);

        List<Card>[] rows = capture(d, p, 1, 0);

        assertTrue(rows[0].contains(hunter), "Character: pickable with picks left");
        assertFalse(rows[0].contains(event), "Event: never pickable");
        assertTrue(rows[0].contains(cheap), "Affordable building: pickable");
        assertFalse(rows[0].contains(expensive),"Too expensive building: not pickable");
    }

    // ── OfferCard overload ───────────────────────────────────────────────────

    @Test
    void offerCardOverloadDelegatesPicksFromTile() {
        Card upperCard = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card lowerCard = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Dashboard d = dashboardWith(List.of(upperCard), List.of(lowerCard));
        Player p = new Player("p", Color.RED);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);

        // OfferCard granting 1 upper and 1 lower pick must surface both cards
        // as pickable, exactly as the (player, remainingUpper, remainingLower)
        // overload would for the same values.
        OfferCard offer = new OfferCard(Color.BLUE, 0, 1, 1, 1);
        d.refreshPickableCards(p, offer);

        verify(listener).onRefreshPickableCard(eq(p), eq(1), eq(1),
                argThat(list -> list.contains(upperCard)),
                argThat(list -> list.contains(lowerCard)));
    }

    @Test
    void nullOfferCardIsNoOpAndDoesNotNotifyListeners() {
        Card upperCard = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Dashboard d = dashboardWith(List.of(upperCard), List.of());
        Player p = new Player("p", Color.RED);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);

        assertDoesNotThrow(() -> d.refreshPickableCards(p, null));
        verify(listener, never()).onRefreshPickableCard(any(), anyInt(), anyInt(), any(), any());
    }

    // ── Row placement ─────────────────────────────────────────────────────────

    @Test
    void cardsPlacedOnUpperRowAppearInUpperRowTotal() {
        Dashboard dashboard = DashboardFactory.create(2);
        Card upperCharacter = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        dashboard.placeOnUpperRow(upperCharacter);

        assertTrue(dashboard.getUpperRowTotal().contains(upperCharacter),
                "Card placed on the upper row must appear in the upper row total");
        assertTrue(dashboard.getLowerRowTotal().isEmpty(),
                "Lower row must remain empty when nothing was placed on it");
    }
}