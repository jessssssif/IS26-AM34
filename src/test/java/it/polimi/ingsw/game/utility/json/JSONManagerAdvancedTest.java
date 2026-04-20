package it.polimi.ingsw.game.utility.json;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class JSONManagerAdvancedTest {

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

    private JSONManager jsonManager;
    private GameStateController controller;
    private Dashboard dashboard;
    private MockEventHandler eventHandler;

    @BeforeEach
    public void setup() {
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        dashboard = setup.dashboard;
        eventHandler = new MockEventHandler();
        controller = new GameStateController(setup.players, dashboard, eventHandler);
        jsonManager = new JSONManager(controller, dashboard, eventHandler);
    }

    @Test
    public void testInvalidCommand() {
        jsonManager.deserialize("{\"command\": \"NON_EXISTENT\", \"nickname\": \"Player1\"}");
        // JSONManager catches Exception and prints to stderr, no ERROR event sent because Command.valueOf fails before switch
    }

    @Test
    public void testInvalidJson() {
        jsonManager.deserialize("invalid-json");
    }

    @Test
    public void testPlaceTotemInvalidIndex() {
        jsonManager.deserialize("{\"command\": \"PLACE_TOTEM\", \"nickname\": \"Player1\", \"tileIndex\": 99}");
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && ((String)e.get("message")).contains("Invalid offer tile index")));
    }

    @Test
    public void testPickCardNotFound() {
        jsonManager.deserialize("{\"command\": \"PICK_CARD\", \"nickname\": \"Player1\", \"cardType\": \"CHARACTER\", \"cardName\": \"GhostCard\", \"fromUpperRow\": true}");
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && ((String)e.get("message")).contains("Card not found")));
    }

    @Test
    public void testExtraCardPickNotFound() {
        jsonManager.deserialize("{\"command\": \"EXTRA_CARD_PICK\", \"nickname\": \"Player1\", \"cardType\": \"CHARACTER\", \"cardName\": \"GhostCard\"}");
        assertTrue(eventHandler.events.stream().anyMatch(e -> "ERROR".equals(e.get("event")) && ((String)e.get("message")).contains("Card not found")));
    }
    
    @Test
    public void testFullJsonFlow() {
        // Color choice
        jsonManager.deserialize("{\"command\": \"COLOR_CHOICE\", \"nickname\": \"Player1\", \"color\": \"RED\"}");
        jsonManager.deserialize("{\"command\": \"COLOR_CHOICE\", \"nickname\": \"Player2\", \"color\": \"BLUE\"}");
        
        // Find which player goes first
        String first = (String) eventHandler.events.stream()
                .filter(e -> "PLACE_YOUR_TOTEM".equals(e.get("event")))
                .reduce((a, b) -> b).get().get("recipient");
        
        // Place totem
        jsonManager.deserialize("{\"command\": \"PLACE_TOTEM\", \"nickname\": \"" + first + "\", \"tileIndex\": 0}");
        
        // End turn
        jsonManager.deserialize("{\"command\": \"END_TURN\", \"nickname\": \"" + first + "\"}");
    }
}
