package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.buildings.ExtraTurn;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.game.model.dashboard.PositionCard;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ExtraTurnBuildingTimingTest {

    /**
     * The ExtraTurn building must fire AFTER all players complete their actions
     * (totems returned), but BEFORE end-of-round events.
     * Rulebook appendix:
     * "In questo e nei successivi round, dopo aver risolto tutte le azioni
     *  (una volta che tutti i Totem sono tornati sulla tessera Ordine di Turno)
     *  e prima della fase Fine del Round, potete prendere 1 carta..."
     */
    @Test
    void extraTurnPausesRoundBeforeEndOfRoundCallback() {
        // Two players; one owns ExtraTurn.
        // After both complete normal actions, round should NOT end until extra pick is resolved.

        Card upperCard = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card lowerCard = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card extraCard = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper
        OfferCard tileB = new OfferCard(null, 0, 1, 1, 0); // 1 lower
        OfferTrace trace = new OfferTrace(List.of(tileB, tileC));
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(2, 0, null));
        lb.add(new PositionCard(0, -2, null));

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(List.of(upperCard, extraCard)),
                new ArrayList<>(List.of(lowerCard)),
                trace, lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.setColor(Color.RED);
        b.setColor(Color.BLUE);
        dashboard.initializeTurnOrderTile(List.of(a, b));

        // Player A owns ExtraTurn building
        a.addBuildingCard(new ExtraTurn(Era.I, CardType.BUILDING, BuildingName.EXTRA_TURN, 0));

        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = new RoundController(
                List.of(a, b), dashboard,
                roundEnded::incrementAndGet
        );

        // Phase 1: both place totems
        ctrl.handleTotemPlacement("a", tileB);
        ctrl.handleTotemPlacement("b", tileC);

        // Phase 2: both complete normal actions
        ctrl.handleCardPick("a", lowerCard, false);
        ctrl.handleTurnEnd("a");

        ctrl.handleCardPick("b", upperCard, true);
        ctrl.handleTurnEnd("b");

        // All actions done — ExtraTurn should have fired, round must NOT end yet
        assertEquals(0, roundEnded.get());

        // Resolve the extra pick
        ctrl.handleExtraCardPick("a", extraCard);

        // Now round ends
        assertEquals(1, roundEnded.get());
    }

    @Test
    void noExtraTurnBuildingRoundEndsImmediately() {
        Card upper = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card lower = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1);
        OfferCard tileB = new OfferCard(null, 0, 1, 1, 0);
        OfferTrace trace = new OfferTrace(List.of(tileB, tileC));
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(2, 0, null));
        lb.add(new PositionCard(0, -2, null));

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(List.of(upper)),
                new ArrayList<>(List.of(lower)),
                trace, lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.setColor(Color.RED);
        b.setColor(Color.BLUE);
        dashboard.initializeTurnOrderTile(List.of(a, b));

        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = new RoundController(
                List.of(a, b), dashboard,
                roundEnded::incrementAndGet
        );

        ctrl.handleTotemPlacement("a", tileB);
        ctrl.handleTotemPlacement("b", tileC);
        ctrl.handleCardPick("a", lower, false);
        ctrl.handleTurnEnd("a");
        ctrl.handleCardPick("b", upper, true);
        ctrl.handleTurnEnd("b");

        assertEquals(1, roundEnded.get()); // ends immediately, no ExtraTurn
    }

    @Test
    void extraTurnCanBeSkipped() {
        Card upperCard = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card lowerCard = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper
        OfferCard tileB = new OfferCard(null, 0, 1, 1, 0); // 1 lower
        OfferTrace trace = new OfferTrace(List.of(tileB, tileC));
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(2, 0, null));
        lb.add(new PositionCard(0, -2, null));

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(List.of(upperCard)),
                new ArrayList<>(List.of(lowerCard)),
                trace, lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.setColor(Color.RED);
        b.setColor(Color.BLUE);
        dashboard.initializeTurnOrderTile(List.of(a, b));

        a.addBuildingCard(new ExtraTurn(Era.I, CardType.BUILDING, BuildingName.EXTRA_TURN, 0));

        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = new RoundController(
                List.of(a, b), dashboard,
                roundEnded::incrementAndGet
        );

        ctrl.handleTotemPlacement("a", tileB);
        ctrl.handleTotemPlacement("b", tileC);

        ctrl.handleCardPick("a", lowerCard, false);
        ctrl.handleTurnEnd("a");

        ctrl.handleCardPick("b", upperCard, true);
        ctrl.handleTurnEnd("b");

        assertEquals(0, roundEnded.get());

        ctrl.handleExtraTurnSkip("a");

        assertEquals(1, roundEnded.get());
    }
}
