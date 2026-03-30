package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.dashboard.OfferTrace;
import it.polimi.ingsw.model.dashboard.PositionCard;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests legal and illegal operations during a round:
 * - Wrong player cannot act
 * - Pick limit enforcement (per row)
 * - Mandatory character pick before ending turn
 * - Turn order integrity
 */
class TurnLegalityTest {

    private Dashboard dashboard;
    private Player alice;
    private Player bob;
    private OfferCard tileB; // 1 lower pick
    private OfferCard tileC; // 1 upper pick
    private Card upperCard;
    private Card lowerCard;
    private AtomicInteger roundEnded;
    private RoundController ctrl;

    @BeforeEach
    void setUp() {
        upperCard = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        lowerCard = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);

        tileB = new OfferCard(null, 0, 1, 1, 0); // B: 1 lower
        tileC = new OfferCard(null, 0, 2, 0, 1); // C: 1 upper
        OfferTrace trace = new OfferTrace(List.of(tileB, tileC));

        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(2, 0, null));
        lb.add(new PositionCard(0, -2, null));

        dashboard = new Dashboard(
                new ArrayList<>(List.of(upperCard)),
                new ArrayList<>(List.of(lowerCard)),
                trace, lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        alice = new Player("alice", Color.RED);
        bob   = new Player("bob",   Color.BLUE);
        alice.setColor(Color.RED);
        bob.setColor(Color.BLUE);
        dashboard.initializeTurnOrderTile(List.of(alice, bob));

        roundEnded = new AtomicInteger();
        ctrl = new RoundController(List.of(alice, bob), dashboard,
                roundEnded::incrementAndGet, new NoopListener());
    }

    // ── Totem placement order ──────────────────────────────────────────────

    @Test
    void wrongPlayerCannotPlaceTotemOutOfOrder() {
        // alice is first in turn order — bob tries to go first
        ctrl.handleTotemPlacement("bob", tileB);

        // bob's totem should not be on the track
        assertNull(dashboard.getOfferCardForPlayer(bob));
        // alice's position is unaffected
        assertNull(dashboard.getOfferCardForPlayer(alice));
    }

    @Test
    void correctPlayerPlacesTotem() {
        ctrl.handleTotemPlacement("alice", tileB);
        assertEquals(tileB, dashboard.getOfferCardForPlayer(alice));
    }

    @Test
    void playerCannotPlaceTotemOnOccupiedTile() {
        ctrl.handleTotemPlacement("alice", tileB);
        ctrl.handleTotemPlacement("bob", tileB); // tile already taken

        // bob should not have been placed (tile is occupied by alice)
        assertNull(dashboard.getOfferCardForPlayer(bob));
    }

    // ── Card pick order ────────────────────────────────────────────────────

    @Test
    void wrongPlayerCannotPickCard() {
        ctrl.handleTotemPlacement("alice", tileB);
        ctrl.handleTotemPlacement("bob", tileC);

        // alice acts first in offer-track order (tileB < tileC)
        // bob tries to pick before alice has gone
        ctrl.handleCardPick("bob", upperCard, true);

        assertTrue(dashboard.getUpperRowTotal().contains(upperCard));
    }

    @Test
    void playerCannotExceedUpperPickLimit() {
        Card extraUpper = new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false);
        dashboard.getUpperRow().add(extraUpper);

        ctrl.handleTotemPlacement("alice", tileC); // 1 upper pick
        ctrl.handleTotemPlacement("bob", tileB);

        ctrl.handleCardPick("alice", upperCard, true);  // uses the 1 allowed pick
        ctrl.handleCardPick("alice", extraUpper, true); // should be rejected

        // extraUpper must still be in the row
        assertTrue(dashboard.getUpperRowTotal().contains(extraUpper));
    }

    @Test
    void playerCannotExceedLowerPickLimit() {
        Card extraLower = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        dashboard.getLowerRow().add(extraLower);

        ctrl.handleTotemPlacement("alice", tileB); // 1 lower pick
        ctrl.handleTotemPlacement("bob", tileC);

        ctrl.handleCardPick("alice", lowerCard, false);  // uses the 1 allowed pick
        ctrl.handleCardPick("alice", extraLower, false); // should be rejected

        assertTrue(dashboard.getLowerRowTotal().contains(extraLower));
    }

    @Test
    void playerCannotPickFromWrongRow() {
        // tileB gives only lower picks — alice tries to pick from upper
        ctrl.handleTotemPlacement("alice", tileB); // 0 upper picks
        ctrl.handleTotemPlacement("bob", tileC);

        ctrl.handleCardPick("alice", upperCard, true); // should be rejected (0 upper picks allowed)

        assertTrue(dashboard.getUpperRowTotal().contains(upperCard));
    }

    // ── Mandatory character pick enforcement ───────────────────────────────

    @Test
    void turnEndRejectedWhenOnlyCharactersInRowAndPickNotUsed() {
        // lowerCard is a Hunter; tileB gives 1 lower pick; no buildings in lower row
        ctrl.handleTotemPlacement("alice", tileB);
        ctrl.handleTotemPlacement("bob", tileC);

        ctrl.handleTurnEnd("alice"); // rejected: character available

        assertEquals(0, roundEnded.get());
        assertTrue(dashboard.getLowerRowTotal().contains(lowerCard));
    }

    @Test
    void turnEndRejectedEvenWhenBuildingAlsoPresentInRow() {
        // Building in lower row alongside character: character is still mandatory
        BuildingCard building = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
        dashboard.getLowerRow().add(building);

        ctrl.handleTotemPlacement("alice", tileB); // 1 lower pick
        ctrl.handleTotemPlacement("bob", tileC);

        // Alice must still pick the character even though a building is also available
        ctrl.handleTurnEnd("alice"); // rejected

        assertEquals(0, roundEnded.get());
    }

    @Test
    void turnEndAllowedAfterMandatoryPickCompleted() {
        ctrl.handleTotemPlacement("alice", tileB);
        ctrl.handleTotemPlacement("bob", tileC);

        ctrl.handleCardPick("alice", lowerCard, false);
        ctrl.handleTurnEnd("alice"); // now legal

        ctrl.handleCardPick("bob", upperCard, true);
        ctrl.handleTurnEnd("bob");

        assertEquals(1, roundEnded.get());
    }

    @Test
    void wrongPlayerCannotEndTurn() {
        ctrl.handleTotemPlacement("alice", tileB);
        ctrl.handleTotemPlacement("bob", tileC);

        // bob is not the current action player — alice is first
        ctrl.handleCardPick("alice", lowerCard, false);
        ctrl.handleTurnEnd("bob"); // bob tries to end turn out of order

        // round must not have ended (alice still needs to end her turn)
        assertEquals(0, roundEnded.get());
    }

    // ── Unknown player guard ───────────────────────────────────────────────

    @Test
    void unknownPlayerActionsAreIgnored() {
        ctrl.handleTotemPlacement("ghost", tileB);
        assertNull(dashboard.getOfferCardForPlayer(alice));
        assertNull(dashboard.getOfferCardForPlayer(bob));

        ctrl.handleTotemPlacement("alice", tileB);
        ctrl.handleTotemPlacement("bob", tileC);
        ctrl.handleCardPick("ghost", upperCard, true);
        assertTrue(dashboard.getUpperRowTotal().contains(upperCard));
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private static final class NoopListener implements PlayerListener {
        @Override public void onCharacterCardAdded(Player p, CharacterCard c) { }
        @Override public void onBuildingCardAdded(Player p, BuildingCard b, int cost) { }
        @Override public void onFoodChanged(Player p, int food) { }
        @Override public void onPrestigeChanged(Player p, int pp) { }
        @Override public void onEndGameBuildingEffectComputed(Player p, BuildingCard b, int pp) { }
    }
}