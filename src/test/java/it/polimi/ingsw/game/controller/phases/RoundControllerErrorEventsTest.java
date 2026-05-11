package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

public class RoundControllerErrorEventsTest {

    private static class MockEventHandler implements EventHandler {
        public final List<Map<String, Object>> events = new ArrayList<>();
        private final Map<String, Object> current = new LinkedHashMap<>();

        @Override
        public void addEvent(String key, Object value) {
            current.put(key, value);
        }

        @Override
        public void sendAllEvents() {
            if (current.isEmpty()) return;
            events.add(new LinkedHashMap<>(current));
            current.clear();
        }
    }

    private RoundController roundController;
    private Dashboard dashboard;
    private List<Player> players;
    private MockEventHandler eventHandler;

    @BeforeEach
    public void setup() {
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        dashboard = setup.dashboard;
        players = setup.players;
        // Assign colors to ensure turn order is established
        for (int i = 0; i < players.size(); i++) {
            players.get(i).setColor(Color.values()[i]);
        }
        dashboard.initializeTurnOrderTile(players);
        
        // Ensure rows have character cards for mandatory pick tests
        dashboard.clearUpperRow();
        dashboard.clearLowerRow();
        dashboard.placeOnUpperRow(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        dashboard.placeOnLowerRow(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));

        eventHandler = new MockEventHandler();
        roundController = new RoundController(players, dashboard, () -> {}, eventHandler);
    }

    private OfferCard findOfferTile(Predicate<OfferCard> predicate) {
        return dashboard.getOfferTrace().getOfferCards().stream()
                .filter(predicate)
                .findFirst()
                .orElseThrow();
    }

    private void startPhase2(OfferCard firstTile, OfferCard secondTile) {
        List<Player> turnOrder = dashboard.getPlayersInTurnOrder(players);
        roundController.handleTotemPlacement(turnOrder.get(0).getNickname(), firstTile);
        roundController.handleTotemPlacement(turnOrder.get(1).getNickname(), secondTile);
    }

    private void assertErrorMessage(String expected) {
        assertTrue(eventHandler.events.stream().anyMatch(e ->
                        "ERROR".equals(e.get("event")) && expected.equals(e.get("message"))),
                "Expected error message: " + expected);
    }

    private void assertErrorContains(String fragment) {
        assertTrue(eventHandler.events.stream().anyMatch(e -> {
                    Object message = e.get("message");
                    if (!"ERROR".equals(e.get("event"))) return false;
                    try {
                        return ((String) message).contains(fragment);
                    } catch (ClassCastException | NullPointerException notAString) {
                        return false;
                    }
                }),
                "Expected error containing: " + fragment);
    }

    @Test
    public void testHandleTotemPlacementErrors() {
        roundController.handleTotemPlacement("Unknown", null);
        assertErrorMessage("Unknown player.");
        
        eventHandler.events.clear();
        List<Player> turnOrder = dashboard.getPlayersInTurnOrder(players);
        Player notFirst = turnOrder.get(1);
        roundController.handleTotemPlacement(notFirst.getNickname(), dashboard.getOfferTrace().getOfferCards().get(0));
        assertErrorContains("Not your turn to place");
    }

    @Test
    public void testHandleCardPickUnknownPlayer() {
        roundController.handleCardPick("Unknown", null, true);
        assertErrorMessage("Unknown player.");
    }

    @Test
    public void testHandleCardPickNotYourTurn() {
        eventHandler.events.clear();
        OfferCard lowerOnly = findOfferTile(tile -> tile.getPicksFromUpper() == 0 && tile.getPicksFromLower() > 0);
        OfferCard upperOnly = findOfferTile(tile -> tile.getPicksFromUpper() > 0 && tile != lowerOnly);
        startPhase2(lowerOnly, upperOnly);

        List<Player> actionOrder = dashboard.getPlayersInOfferOrder(players);
        Player second = actionOrder.get(1);

        roundController.handleCardPick(second.getNickname(), dashboard.getUpperRowTotal().get(0), true);
        assertErrorMessage("Not your turn to pick cards.");
    }

    @Test
    public void testHandleCardPickLimitErrors() {
        OfferCard lowerOnly = findOfferTile(tile -> tile.getPicksFromUpper() == 0 && tile.getPicksFromLower() > 0);
        OfferCard upperOnly = findOfferTile(tile -> tile.getPicksFromUpper() > 0 && tile != lowerOnly);
        startPhase2(lowerOnly, upperOnly);

        List<Player> actionOrder = dashboard.getPlayersInOfferOrder(players);
        Player first = actionOrder.get(0);
        OfferCard firstTile = dashboard.getOfferCardForPlayer(first);

        eventHandler.events.clear();
        if (firstTile.getPicksFromUpper() == 0) {
            roundController.handleCardPick(first.getNickname(), dashboard.getUpperRowTotal().get(0), true);
            assertErrorContains("maximum");
            assertErrorContains("upper row");
        } else {
            roundController.handleCardPick(first.getNickname(), dashboard.getLowerRowTotal().get(0), false);
            assertErrorContains("maximum");
            assertErrorContains("lower row");
        }
    }

    @Test
    public void testHandleCardPickUnavailableCard() {
        OfferCard upperOnly = findOfferTile(tile -> tile.getPicksFromUpper() > 0 && tile.getPicksFromLower() == 0);
        OfferCard otherTile = findOfferTile(tile -> tile != upperOnly);
        startPhase2(upperOnly, otherTile);
        
        List<Player> actionOrder = dashboard.getPlayersInOfferOrder(players);
        Player first = actionOrder.get(0);
        OfferCard firstTile = dashboard.getOfferCardForPlayer(first);

        eventHandler.events.clear();
        Card fakeCard = new Hunter(Era.III, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        boolean fromUpper = firstTile.getPicksFromUpper() > 0;
        roundController.handleCardPick(first.getNickname(), fakeCard, fromUpper);
        assertErrorContains("Selected card is not available");
        assertErrorContains(fromUpper ? "upper row" : "lower row");
    }

    @Test
    public void testMandatoryPickViolation() {
        // Advance to Phase 2
        List<Player> turnOrder = dashboard.getPlayersInTurnOrder(players);
        roundController.handleTotemPlacement(turnOrder.get(0).getNickname(), dashboard.getOfferTrace().getOfferCards().get(0));
        roundController.handleTotemPlacement(turnOrder.get(1).getNickname(), dashboard.getOfferTrace().getOfferCards().get(1));
        
        Player first = dashboard.getPlayersInOfferOrder(players).get(0);

        eventHandler.events.clear();
        // Attempt to end turn without picking characters if available
        roundController.handleTurnEnd(first.getNickname());
        assertErrorContains("must pick all available Character cards");
    }

    @Test
    public void testExtraTurnErrors() {
        roundController.handleExtraCardPick(players.get(0).getNickname(), null);
        assertErrorMessage("Not your extra turn.");
        
        eventHandler.events.clear();
        roundController.handleExtraTurnSkip(players.get(0).getNickname());
        assertErrorMessage("Not your extra turn.");
    }

    @Test
    public void testHandleTurnEndErrors() {
        roundController.handleTurnEnd("Unknown");
        assertErrorMessage("Unknown player.");
        
        eventHandler.events.clear();
        roundController.handleTurnEnd(players.get(0).getNickname());
        // It's placement phase, so it's not Phase 2 turn yet
        assertErrorMessage("Not your turn.");
    }
}
