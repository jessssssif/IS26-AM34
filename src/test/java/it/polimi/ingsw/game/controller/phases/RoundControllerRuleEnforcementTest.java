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
class RoundControllerRuleEnforcementTest {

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
                roundEnded::incrementAndGet);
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

        ctrl.handleTotemPlacement("alice", tileB); // first in offer order
        ctrl.handleTotemPlacement("bob", tileC);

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
    void turnEndAllowedWhenOnlyBuildingsAvailable() {
        dashboard.getLowerRow().clear();
        BuildingCard building = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
        dashboard.getUpperRow().clear();
        dashboard.getUpperRow().add(building);

        ctrl.handleTotemPlacement("alice", tileB); // first in offer order
        ctrl.handleTotemPlacement("bob", tileC);

        ctrl.handleTurnEnd("alice"); // allowed: no character cards to pick
        ctrl.handleTurnEnd("bob");

        assertEquals(1, roundEnded.get());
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
    void turnEndRejectedWhenOnlyCharactersInUpperRowAndPickNotUsed() {
        Card upper = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper pick
        Dashboard single = singlePlayerDashboard(
                new ArrayList<>(List.of(upper)),
                new ArrayList<>(),
                List.of(tileC),
                new ArrayList<>(List.of(new PositionCard(0, -2, null)))
        );
        Player p = singlePlayerOn(single);
        AtomicInteger ended = new AtomicInteger();
        RoundController round = singlePlayerController(List.of(p), single, ended);

        round.handleTotemPlacement("p", tileC);
        round.handleTurnEnd("p");

        assertEquals(0, ended.get());
    }

    @Test
    void turnEndRejectedWhenUpperRowHasCharacterAndBuilding() {
        Card upper = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        BuildingCard building = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 4);
        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper pick
        Dashboard single = singlePlayerDashboard(
                new ArrayList<>(List.of(upper, building)),
                new ArrayList<>(),
                List.of(tileC),
                new ArrayList<>(List.of(new PositionCard(0, -2, null)))
        );
        Player p = singlePlayerOn(single);
        AtomicInteger ended = new AtomicInteger();
        RoundController round = singlePlayerController(List.of(p), single, ended);

        round.handleTotemPlacement("p", tileC);
        round.handleTurnEnd("p");

        assertEquals(0, ended.get());
    }

    @Test
    void turnEndAllowedWhenUpperRowHasNoCharacters() {
        Card event = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);
        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper pick
        Dashboard single = singlePlayerDashboard(
                new ArrayList<>(List.of(event)),
                new ArrayList<>(),
                List.of(tileC),
                new ArrayList<>(List.of(new PositionCard(0, -2, null)))
        );
        Player p = singlePlayerOn(single);
        AtomicInteger ended = new AtomicInteger();
        RoundController round = singlePlayerController(List.of(p), single, ended);

        round.handleTotemPlacement("p", tileC);
        round.handleTurnEnd("p");

        assertEquals(1, ended.get());
    }

    @Test
    void turnEndAllowedWhenUpperPickLimitReached() {
        Card upper = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper pick
        Dashboard single = singlePlayerDashboard(
                new ArrayList<>(List.of(upper)),
                new ArrayList<>(),
                List.of(tileC),
                new ArrayList<>(List.of(new PositionCard(0, -2, null)))
        );
        Player p = singlePlayerOn(single);
        AtomicInteger ended = new AtomicInteger();
        RoundController round = singlePlayerController(List.of(p), single, ended);

        round.handleTotemPlacement("p", tileC);
        round.handleCardPick("p", upper, true);
        round.handleTurnEnd("p");

        assertEquals(1, ended.get());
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

    private Dashboard singlePlayerDashboard(List<Card> upper, List<Card> lower,
                                            List<OfferCard> offers, List<PositionCard> lb) {
        return new Dashboard(
                upper, lower, new OfferTrace(offers), lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
    }

    private Player singlePlayerOn(Dashboard dashboard) {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        dashboard.initializeTurnOrderTile(List.of(p));
        return p;
    }

    private RoundController singlePlayerController(List<Player> players, Dashboard dashboard, AtomicInteger roundEnded) {
        return new RoundController(players, dashboard, roundEnded::incrementAndGet);
    }
}
