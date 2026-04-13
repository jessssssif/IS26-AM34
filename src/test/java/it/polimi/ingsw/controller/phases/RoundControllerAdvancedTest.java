package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.controller.listener.EventHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class RoundControllerAdvancedTest {

    private static class MockEventHandler implements EventHandler {
        public final List<Map<String, Object>> events = new ArrayList<>();
        private final Map<String, Object> current = new LinkedHashMap<>();

        @Override
        public void AddEvent(String key, Object value) {
            current.put(key, value);
        }

        @Override
        public void SendAllEvents() {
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
        eventHandler = new MockEventHandler();
        roundController = new RoundController(players, dashboard, () -> {}, eventHandler);
    }

    @Test
    public void testHandleTotemPlacementErrors() {
        roundController.handleTotemPlacement("Unknown", null);
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && "Unknown player.".equals(e.get("message"))));
        
        eventHandler.events.clear();
        // Not Player2's turn to place
        roundController.handleTotemPlacement("Player2", dashboard.getOfferTrace().getOfferCards().get(0));
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && ((String)e.get("message")).contains("Not your turn to place")));
    }

    @Test
    public void testHandleCardPickErrors() {
        roundController.handleCardPick("Unknown", null, true);
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && "Unknown player.".equals(e.get("message"))));

        eventHandler.events.clear();
        roundController.handleCardPick("Player1", null, true);
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && "Not your turn to pick cards.".equals(e.get("message"))));
        
        // Place totem but it's not Phase 2 yet
        roundController.handleTotemPlacement("Player1", dashboard.getOfferTrace().getOfferCards().get(0));
        eventHandler.events.clear();
        roundController.handleCardPick("Player1", null, true);
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && "Not your turn to pick cards.".equals(e.get("message"))));
    }

    @Test
    public void testExtraTurnErrors() {
        roundController.handleExtraCardPick("Player1", null);
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && "Not your extra turn.".equals(e.get("message"))));
        
        eventHandler.events.clear();
        roundController.handleExtraTurnSkip("Player1");
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && "Not your extra turn.".equals(e.get("message"))));
    }

    @Test
    public void testHandleTurnEndErrors() {
        roundController.handleTurnEnd("Unknown");
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && "Unknown player.".equals(e.get("message"))));
        
        eventHandler.events.clear();
        roundController.handleTurnEnd("Player1");
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && "Not your turn.".equals(e.get("message"))));
    }
}
