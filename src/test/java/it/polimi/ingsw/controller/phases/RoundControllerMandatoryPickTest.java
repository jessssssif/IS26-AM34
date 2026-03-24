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
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RoundControllerMandatoryPickTest {

    /**
     * Rulebook p.4:
     * "Se, invece, ci sono ancora carte Personaggio disponibili, dovete prenderle."
     * A player cannot END_TURN while entitled picks remain and characters are available.
     */
    @Test
    void turnEndRejectedWhenCharacterPickStillAvailable() {
        Card upper = new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper pick
        OfferTrace trace = new OfferTrace(List.of(tileC));
        List<PositionCard> lb = List.of(new PositionCard(0, -2, null));

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(List.of(upper)), new ArrayList<>(),
                trace, lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        dashboard.initializeTurnOrderTile(List.of(p));

        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = new RoundController(
                List.of(p), dashboard,
                roundEnded::incrementAndGet,
                new NoopPlayerListener()
        );

        ctrl.handleTotemPlacement("p", tileC);
        // Player has 1 upper pick available and a character is there — END_TURN must be rejected
        ctrl.handleTurnEnd("p");

        assertEquals(0, roundEnded.get()); // round must not have ended
        assertEquals(1, dashboard.getUpperRow().size()); // card still there
    }

    @Test
    void turnEndAllowedWhenUpperRowHasNoCharacters() {
        // Upper row has only an event card — not pickable, so mandatory pick rule doesn't apply
        Card event = new it.polimi.ingsw.model.cards.events.Hunt(
                CardType.EVENT, Era.I, EventCardType.HUNT, 1);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1);
        OfferTrace trace = new OfferTrace(List.of(tileC));
        List<PositionCard> lb = new ArrayList<>(List.of(new PositionCard(0, -2, null)));

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(List.of(event)), new ArrayList<>(),
                trace, lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        dashboard.initializeTurnOrderTile(List.of(p));

        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = new RoundController(
                List.of(p), dashboard,
                roundEnded::incrementAndGet,
                new NoopPlayerListener()
        );

        ctrl.handleTotemPlacement("p", tileC);
        ctrl.handleTurnEnd("p"); // Should succeed — only event in upper, no characters to pick

        assertEquals(1, roundEnded.get());
    }

    @Test
    void turnEndAllowedWhenPickLimitAlreadyReached() throws Exception {
        Card upper = new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper pick
        OfferTrace trace = new OfferTrace(List.of(tileC));
        List<PositionCard> lb = new ArrayList<>(List.of(new PositionCard(0, -2, null)));

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(List.of(upper)), new ArrayList<>(),
                trace, lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        dashboard.initializeTurnOrderTile(List.of(p));

        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = new RoundController(
                List.of(p), dashboard,
                roundEnded::incrementAndGet,
                new NoopPlayerListener()
        );

        ctrl.handleTotemPlacement("p", tileC);
        ctrl.handleCardPick("p", upper, true); // use the 1 upper pick
        ctrl.handleTurnEnd("p");               // now at limit — allowed

        assertEquals(1, roundEnded.get());
    }

    private static final class NoopPlayerListener implements PlayerListener {
        @Override public void onCharacterCardAdded(Player p, CharacterCard c) { }
        @Override public void onBuildingCardAdded(Player p, BuildingCard b, int cost) { }
        @Override public void onFoodChanged(Player p, int food) { }
        @Override public void onPrestigeChanged(Player p, int pp) { }
        @Override public void onEndGameBuildingEffectComputed(Player p, BuildingCard b, int pp) { }
    }
}
