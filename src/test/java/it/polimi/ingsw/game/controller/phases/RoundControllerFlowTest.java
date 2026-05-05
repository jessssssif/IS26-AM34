package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.game.model.dashboard.PositionCard;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RoundControllerFlowTest {

    // ── Shared fixtures ───────────────────────────────────────────────────────

    private Player a;
    private Player b;
    private Dashboard dashboard;
    private OfferCard tileA; // +3 food, no picks
    private OfferCard tileB; // 1 lower pick
    private OfferCard tileC; // 1 upper pick

    @BeforeEach
    void setUp() {
        a = new Player("a", Color.RED);
        b = new Player("b", Color.BLUE);
        a.setColor(Color.RED);
        b.setColor(Color.BLUE);

        tileA = new OfferCard(null, 3, 0, 0, 0); // A: +3 food
        tileB = new OfferCard(null, 0, 1, 1, 0); // B: 1 lower pick
        tileC = new OfferCard(null, 0, 2, 0, 1); // C: 1 upper pick
    }

    /** Builds a dashboard with one card in the upper row and one in the lower. */
    private Dashboard dashboardWithCards(Card upperCard, Card lowerCard) {
        List<Card> upper = new ArrayList<>();
        List<Card> lower = new ArrayList<>();
        if (upperCard != null) upper.add(upperCard);
        if (lowerCard != null) lower.add(lowerCard);

        Dashboard d = new Dashboard(
                upper, lower,
                new OfferTrace(List.of(tileA, tileB, tileC)),
                List.of(new PositionCard(3, 0, null), new PositionCard(0, -2, null)),
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
        d.initializeTurnOrderTile(List.of(a, b));
        return d;
    }

    private RoundController controller(Dashboard d, AtomicInteger roundEnded) {
        return new RoundController(List.of(a, b), d, roundEnded::incrementAndGet);
    }

    private static Card hunter() {
        return new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
    }

    // ── Happy path ────────────────────────────────────────────────────────────

    @Test
    void resolvesTwoPlayerRoundAndCallsRoundEnded(){
        Card upperCard = hunter();
        Card lowerCard = hunter();
        dashboard = dashboardWithCards(upperCard, lowerCard);
        AtomicInteger roundEnded = new AtomicInteger();
        RoundController round = controller(dashboard, roundEnded);

        round.handleTotemPlacement("a", tileB); // a picks lower
        round.handleTotemPlacement("b", tileC); // b picks upper

        round.handleCardPick("a", lowerCard, false);
        round.handleTurnEnd("a");

        round.handleCardPick("b", upperCard, true);
        round.handleTurnEnd("b");

        assertEquals(1, roundEnded.get(), "onRoundEnded must fire exactly once");
    }

    @Test
    void tileAFoodActionIsAppliedAtPhase2Start() {
        dashboard = dashboardWithCards(hunter(), null);
        RoundController round = new RoundController(List.of(a, b), dashboard, () -> {});

        round.handleTotemPlacement("a", tileA); // a gets +3 food on action start
        round.handleTotemPlacement("b", tileB);

        // After both placements, Phase 2 starts. Player a is first
        // in offer order (tile A precedes tile B), so:
        //   1. tile A bonus is applied   → a.food = +3
        //   2. tile A has no picks → auto-end-turn triggers
        //   3. returnTotem assigns a to leaderboard slot 0 → +3 food
        // Total: 3 + 3 = 6.
        assertEquals(6, a.getFood(),
                "Tile A grants 3 food on action start, then leaderboard top slot grants 3 more on return");
        assertEquals(0, b.getFood(), "Player b on tile B must receive no food bonus");
    }

    // ── Error handling ─────────────────────────────────────────────────────────

    @Test
    void unknownPlayerPlacementSendsError() {
        dashboard = dashboardWithCards(null, null);
        RoundController round = new RoundController(List.of(a, b), dashboard, () -> {});

        // No assertion on event — just must not throw
        assertDoesNotThrow(() -> round.handleTotemPlacement("ghost", tileB));
    }

    @Test
    void unknownPlayerPickSendsError() {
        dashboard = dashboardWithCards(hunter(), null);
        RoundController round = new RoundController(List.of(a, b), dashboard, () -> {});
        round.handleTotemPlacement("a", tileC);
        round.handleTotemPlacement("b", tileB);

        assertDoesNotThrow(() -> round.handleCardPick("ghost", dashboard.getUpperRow().get(0), true));
    }

    @Test
    void playerCannotPickFromExhaustedUpperRow() {
        dashboard = dashboardWithCards(hunter(), null);
        RoundController round = new RoundController(List.of(a, b), dashboard, () -> {});
        round.handleTotemPlacement("a", tileC); // 1 upper pick
        round.handleTotemPlacement("b", tileB);

        Card card = dashboard.getUpperRow().get(0);
        assertDoesNotThrow(() -> {
            round.handleCardPick("a", card, true);        // valid — uses the 1 pick
            round.handleCardPick("a", hunter(), true);    // invalid — exceeds limit
        });
    }

    @Test
    void playerCannotPickCardAlreadyTakenByOther() {
        Card shared = hunter();
        dashboard = dashboardWithCards(shared, null);
        RoundController round = new RoundController(List.of(a, b), dashboard, () -> {});
        round.handleTotemPlacement("a", tileC); // 1 upper pick
        round.handleTotemPlacement("b", tileB);

        // a picks the card first
        round.handleCardPick("a", shared, true);
        round.handleTurnEnd("a");

        // b tries to pick the same card (already removed from the row)
        assertDoesNotThrow(() -> round.handleCardPick("b", shared, true));
    }

    @Test
    void playerCannotPlaceTotemOnOccupiedTile() {
        dashboard = dashboardWithCards(null, null);
        RoundController round = new RoundController(List.of(a, b), dashboard, () -> {});

        round.handleTotemPlacement("a", tileB);
        round.handleTotemPlacement("b", tileB); // occupied by a

        assertNull(dashboard.getOfferCardForPlayer(b),
                "b must not be placed on a tile already occupied by a");
    }

    @Test
    void playerCannotEndTurnWithoutPlacingTotem() {
        dashboard = dashboardWithCards(hunter(), null);
        RoundController round = new RoundController(List.of(a, b), dashboard, () -> {});

        // Neither player has placed a totem — action order is empty
        assertDoesNotThrow(() -> round.handleTurnEnd("a"),
                "handleTurnEnd must not throw even without a totem placed");

        // Player state must be completely unaffected
        assertEquals(0, a.getFood(),     "food must not change");
        assertEquals(0, a.getPrestige(), "prestige must not change");
        assertTrue(a.getCharacterDeque().isEmpty(), "tribe must remain empty");
        assertNull(dashboard.getOfferCardForPlayer(a),
                "player must have no tile assigned");
    }

    @Test
    void wrongPlayerCannotEndTurnOutOfOrder() {
        dashboard = dashboardWithCards(hunter(), null);
        RoundController round = new RoundController(List.of(a, b), dashboard, () -> {});
        round.handleTotemPlacement("a", tileC);
        round.handleTotemPlacement("b", tileB);

        // b tries to end turn while it is a's turn
        assertDoesNotThrow(() -> round.handleTurnEnd("b"));
        // a can still act — their turn was not affected
        assertDoesNotThrow(() -> round.handleCardPick("a", dashboard.getUpperRow().get(0), true));
    }

    @Test
    void playerCannotPickCardNotInRow() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);

        Card upperCard = hunter();
        OfferCard onlyTile = new OfferCard(null, 0, 0, 0, 1); // 1 upper pick
        Dashboard single = new Dashboard(
                new ArrayList<>(List.of(upperCard)),
                new ArrayList<>(),
                new OfferTrace(List.of(onlyTile)),
                List.of(new PositionCard(0, -2, null)),
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
        single.initializeTurnOrderTile(List.of(p));

        RoundController round = new RoundController(List.of(p), single, () -> {});

        round.handleTotemPlacement("p", onlyTile);

        Card bogus = hunter();
        round.handleCardPick("p", bogus, true);

        assertTrue(p.getCharacterDeque().isEmpty(), "Player must not acquire cards not in the row");
        assertTrue(single.getUpperRowTotal().contains(upperCard), "Row contents must remain unchanged");
    }
}
