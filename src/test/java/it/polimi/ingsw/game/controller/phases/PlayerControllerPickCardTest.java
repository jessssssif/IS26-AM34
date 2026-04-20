package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.game.model.dashboard.PositionCard;
import it.polimi.ingsw.game.model.enums.*;
import it.polimi.ingsw.game.utility.exceptions.CardPickException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PlayerControllerPickCardTest {

    private Player player;

    @BeforeEach
    void setUp() {
        player = new Player("p", Color.RED);
        player.setColor(Color.RED);
    }

    private Dashboard dashboardWithBuilding(BuildingCard b) {
        return new Dashboard(
                new ArrayList<>(), new ArrayList<>(),
                new OfferTrace(List.of(new OfferCard(null, 0, 1, 1, 0))),
                List.of(new PositionCard(0, 0, null)),
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(List.of(b)), new ArrayList<>(), Era.I
        );
    }

    private Dashboard emptyDashboard() {
        return new Dashboard(
                new ArrayList<>(), new ArrayList<>(),
                new OfferTrace(List.of(new OfferCard(null, 0, 1, 1, 0))),
                List.of(new PositionCard(0, 0, null)),
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
    }

    // ── Null checks ──────────────────────────────────────────────────────────

    @Test
    void nullPlayerThrowsNullArgument() {
        Card card = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        PlayerController c = new PlayerController(emptyDashboard());

        CardPickException ex = assertThrows(CardPickException.class,
                () -> c.pickCard(null, card, true));

        assertEquals(CardPickException.Reason.NULL_ARGUMENT, ex.getReason());
    }

    // ── Character pick ───────────────────────────────────────────────────────

    @Test
    void characterCardIsAddedToPlayerAndRemovedFromRow() throws Exception {
        Card hunter = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Dashboard d = emptyDashboard();
        d.getUpperRow().add(hunter);
        PlayerController c = new PlayerController(d);

        c.pickCard(player, hunter, true);

        assertFalse(d.getUpperRow().contains(hunter), "Card must be removed from the row");
        assertEquals(1, player.getCharacterDeque().size(), "Card must be in player's tribe");
    }

    // ── Building pick ─────────────────────────────────────────────────────────

    @Test
    void affordableBuildingIsAcquiredAndFoodDeducted() throws Exception {
        BuildingCard b = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
        PlayerController c = new PlayerController(dashboardWithBuilding(b));
        player.addFood(5);

        c.pickCard(player, b, true);

        assertEquals(2, player.getFood(), "Food must be deducted");
        assertTrue(player.getBuildingDeque().contains(b));
    }

    @Test
    void unaffordableBuildingThrowsInsufficientFood() {
        BuildingCard b = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.EXTRA_TURN, 5);
        PlayerController c = new PlayerController(dashboardWithBuilding(b));
        player.addFood(2);

        CardPickException ex = assertThrows(CardPickException.class,
                () -> c.pickCard(player, b, true));

        assertEquals(CardPickException.Reason.INSUFFICIENT_FOOD, ex.getReason());
        assertFalse(player.getBuildingDeque().contains(b), "Building must not be acquired");
    }

    // ── Event card guard ──────────────────────────────────────────────────────

    @Test
    void eventCardThrowsUnsupportedType() {
        Card event = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);
        Dashboard d = emptyDashboard();
        d.getUpperRow().add(event);
        PlayerController c = new PlayerController(d);

        CardPickException ex = assertThrows(CardPickException.class,
                () -> c.pickCard(player, event, true));

        assertEquals(CardPickException.Reason.UNSUPPORTED_CARD_TYPE, ex.getReason());
    }
}
