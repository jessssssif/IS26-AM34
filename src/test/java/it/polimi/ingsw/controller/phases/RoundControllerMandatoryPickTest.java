package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.cards.events.Hunt;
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

/**
 * Rulebook p.4:
 * "Se, invece, ci sono ancora carte Personaggio disponibili, dovete prenderle."
 *
 * Mandatory pick applies ONLY when:
 *   - the player has remaining picks on their offer tile, AND
 *   - the applicable row contains Character cards, AND
 *   - the row contains NO Building cards (buildings are always optional).
 *
 * If buildings are also present in the row, the player may end their turn freely.
 */
class RoundControllerMandatoryPickTest {

    // ── Case 1: only characters in row → END_TURN rejected ───────────────

    @Test
    void turnEndRejectedWhenOnlyCharactersAvailableAndPickNotUsed() {
        Card upper = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper pick
        Dashboard dashboard = dashboardWith(
                new ArrayList<>(List.of(upper)), // upper: character only
                new ArrayList<>(),
                List.of(tileC),
                List.of(new PositionCard(0, -2, null))
        );

        Player p = playerOn(dashboard, tileC);
        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = ctrl(List.of(p), dashboard, roundEnded);

        ctrl.handleTotemPlacement("p", tileC);
        ctrl.handleTurnEnd("p"); // should be rejected

        assertEquals(0, roundEnded.get());
        assertEquals(1, dashboard.getUpperRow().size()); // card still there
    }

    // ── Case 2: character + building both in row → END_TURN still rejected ─

    @Test
    void turnEndRejectedEvenWhenBuildingAlsoPresentAlongsideCharacter() {
        Card upper = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        BuildingCard building = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 4);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper pick
        Dashboard dashboard = dashboardWith(
                new ArrayList<>(List.of(upper, building)),
                new ArrayList<>(),
                List.of(tileC),
                List.of(new PositionCard(0, -2, null))
        );

        Player p = playerOn(dashboard, tileC);
        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = ctrl(List.of(p), dashboard, roundEnded);

        ctrl.handleTotemPlacement("p", tileC);
        ctrl.handleTurnEnd("p"); // rejected: character is mandatory even if building present

        assertEquals(0, roundEnded.get());
    }

    // ── Case 3: only event card in row (not pickable) → END_TURN allowed ─

    @Test
    void turnEndAllowedWhenUpperRowHasNoCharacters() {
        Card event = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1);
        Dashboard dashboard = dashboardWith(
                new ArrayList<>(List.of(event)),
                new ArrayList<>(),
                List.of(tileC),
                new ArrayList<>(List.of(new PositionCard(0, -2, null)))
        );

        Player p = playerOn(dashboard, tileC);
        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = ctrl(List.of(p), dashboard, roundEnded);

        ctrl.handleTotemPlacement("p", tileC);
        ctrl.handleTurnEnd("p"); // only event → no character to pick → allowed

        assertEquals(1, roundEnded.get());
    }

    // ── Case 4: pick limit already reached → END_TURN allowed ────────────

    @Test
    void turnEndAllowedWhenPickLimitAlreadyReached() {
        Card upper = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);

        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper pick
        Dashboard dashboard = dashboardWith(
                new ArrayList<>(List.of(upper)),
                new ArrayList<>(),
                List.of(tileC),
                new ArrayList<>(List.of(new PositionCard(0, -2, null)))
        );

        Player p = playerOn(dashboard, tileC);
        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = ctrl(List.of(p), dashboard, roundEnded);

        ctrl.handleTotemPlacement("p", tileC);
        ctrl.handleCardPick("p", upper, true); // uses the 1 allowed pick
        ctrl.handleTurnEnd("p");               // now at limit → allowed

        assertEquals(1, roundEnded.get());
    }

    // ── Case 5: lower row only characters, tile gives lower picks ─────────

    @Test
    void turnEndRejectedWhenOnlyCharactersInLowerRowAndPickNotUsed() {
        Card lower = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);

        OfferCard tileB = new OfferCard(null, 0, 1, 1, 0); // 1 lower pick
        Dashboard dashboard = dashboardWith(
                new ArrayList<>(),
                new ArrayList<>(List.of(lower)),
                List.of(tileB),
                new ArrayList<>(List.of(new PositionCard(0, -2, null)))
        );

        Player p = playerOn(dashboard, tileB);
        AtomicInteger roundEnded = new AtomicInteger();
        RoundController ctrl = ctrl(List.of(p), dashboard, roundEnded);

        ctrl.handleTotemPlacement("p", tileB);
        ctrl.handleTurnEnd("p"); // should be rejected

        assertEquals(0, roundEnded.get());
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private Dashboard dashboardWith(List<Card> upper, List<Card> lower,
                                    List<OfferCard> offers, List<PositionCard> lb) {
        return new Dashboard(
                upper, lower, new OfferTrace(offers), lb,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
    }

    private Player playerOn(Dashboard dashboard, OfferCard tile) {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        dashboard.initializeTurnOrderTile(List.of(p));
        return p;
    }

    private RoundController ctrl(List<Player> players, Dashboard dashboard, AtomicInteger roundEnded) {
        return new RoundController(players, dashboard, roundEnded::incrementAndGet, new NoopListener());
    }

    private static final class NoopListener implements PlayerListener {
        @Override public void onCharacterCardAdded(Player p, CharacterCard c) { }
        @Override public void onBuildingCardAdded(Player p, BuildingCard b, int cost) { }
        @Override public void onFoodChanged(Player p, int food) { }
        @Override public void onPrestigeChanged(Player p, int pp) { }
        @Override public void onEndGameBuildingEffectComputed(Player p, BuildingCard b, int pp) { }
    }
}