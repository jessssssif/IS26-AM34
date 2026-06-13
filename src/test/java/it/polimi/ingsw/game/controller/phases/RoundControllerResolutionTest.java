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

/**
 * Round-resolution flow for {@link RoundController}: verifies that a full
 * two-player round (totem placement → card picks → turn end) resolves
 * correctly and that the Phase 2 tile-A food bonus is applied at the right
 * time. Error-path behavior (invalid placements/picks, unknown players,
 * out-of-turn actions) is covered separately by
 * {@link RoundControllerErrorEventsTest}.
 */
class RoundControllerResolutionTest {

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
}
