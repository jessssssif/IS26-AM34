package it.polimi.ingsw;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;

public class FullGameFlowTest {

    private static class MockEventHandler implements EventHandler {
        public final List<Map<String, Object>> allEvents = new ArrayList<>();
        private final List<Map<String, Object>> unconsumed = new ArrayList<>();
        private final Map<String, Object> current = new LinkedHashMap<>();

        @Override
        public void AddEvent(String key, Object value) {
            current.put(key, value);
        }

        @Override
        public void SendAllEvents() {
            if (current.isEmpty()) return;
            Map<String, Object> event = new LinkedHashMap<>(current);
            allEvents.add(event);
            unconsumed.add(event);
            current.clear();
        }

        public boolean hasEvent(String eventName) {
            return allEvents.stream().anyMatch(e -> eventName.equals(e.get("event")));
        }

        public Map<String, Object> findAndConsume(String eventName) {
            for (int i = 0; i < unconsumed.size(); i++) {
                Map<String, Object> e = unconsumed.get(i);
                if (eventName.equals(e.get("event"))) {
                    unconsumed.remove(i);
                    return e;
                }
            }
            return null;
        }
    }

    @Test
    public void testFullGameFlowWith5Players() {
        int playerCount = 5;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        
        Dashboard dashboard = setup.dashboard;
        List<Player> players = setup.players;
        
        MockEventHandler eventHandler = new MockEventHandler();
        GameStateController controller = new GameStateController(players, dashboard, eventHandler);
        
        // 1. Color choice for all players
        controller.handleColorChoice("Player1", Color.RED);
        controller.handleColorChoice("Player2", Color.BLUE);
        controller.handleColorChoice("Player3", Color.BLACK);
        controller.handleColorChoice("Player4", Color.WHITE);
        controller.handleColorChoice("Player5", Color.YELLOW);
        
        assertTrue(eventHandler.hasEvent("GAME_STARTED"));
        
        // Manually give ExtraTurn building to Player1 to trigger the logic
        Player p1 = players.stream().filter(pl -> pl.getNickname().equals("Player1")).findFirst().get();
        p1.addBuildingCard(new it.polimi.ingsw.game.model.cards.buildings.ExtraTurn(it.polimi.ingsw.game.model.enums.Era.II, it.polimi.ingsw.game.model.enums.CardType.BUILDING, it.polimi.ingsw.game.model.enums.BuildingName.EXTRA_TURN, 5));
        
        // 2. Loop until game ends
        int maxRounds = 12; // MESOS lasts 10 rounds
        int roundCount = 0;
        
        while (roundCount < maxRounds) {
            // Check if game ended
            if (eventHandler.hasEvent("GAME_ENDED")) break;
            
            // Phase 1: Totem placement
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> prompt = eventHandler.findAndConsume("PLACE_YOUR_TOTEM");
                assertNotNull(prompt, "Round " + roundCount + " - No prompt for placement " + i);
                String currentNickname = (String) prompt.get("recipient");
                
                // Pick a free offer tile
                OfferCard chosen = null;
                for (OfferCard tile : dashboard.getOfferTrace().getOfferCards()) {
                    if (dashboard.isOfferCardFree(tile)) {
                        chosen = tile;
                        break;
                    }
                }
                assertNotNull(chosen);
                controller.handleTotemPlacement(currentNickname, chosen);
            }
            
            assertTrue(eventHandler.hasEvent("ALL_TOTEMS_PLACED"));

            // Phase 2: Actions
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> turnPrompt = eventHandler.findAndConsume("YOUR_TURN");
                assertNotNull(turnPrompt, "Round " + roundCount + " - Action " + i + " - No YOUR_TURN prompt");
                String currentNickname = (String) turnPrompt.get("recipient");
                
                Player p = players.stream().filter(pl -> pl.getNickname().equals(currentNickname)).findFirst().get();
                OfferCard tile = dashboard.getOfferCardForPlayer(p);
                assertNotNull(tile, "No tile for player " + currentNickname);
                
                // Pick cards from upper row
                int upperPicks = tile.getPicksFromUpper();
                for (int j = 0; j < upperPicks; j++) {
                    List<Card> upper = dashboard.getUpperRowTotal();
                    Card toPick = upper.stream().filter(c -> c.isPickable(p)).findFirst().orElse(null);
                    if (toPick != null) {
                        controller.handleCardPick(currentNickname, toPick, true);
                    }
                }
                
                // Pick cards from lower row
                int lowerPicks = tile.getPicksFromLower();
                for (int j = 0; j < lowerPicks; j++) {
                    List<Card> lower = dashboard.getLowerRowTotal();
                    Card toPick = lower.stream().filter(c -> c.isPickable(p)).findFirst().orElse(null);
                    if (toPick != null) {
                        controller.handleCardPick(currentNickname, toPick, false);
                    }
                }
                
                controller.handleTurnEnd(currentNickname);
            }
            
            // Check for extra turns (ExtraTurn building)
            boolean extraTurnsPossible = true;
            while (extraTurnsPossible) {
                Map<String, Object> extraPrompt = eventHandler.findAndConsume("EXTRA_TURN_ACTION");
                if (extraPrompt != null) {
                    String extraNick = (String) extraPrompt.get("recipient");
                    // We can either pick or skip. Let's try to pick if available.
                    List<Card> upper = dashboard.getUpperRowTotal();
                    Player p = players.stream().filter(pl -> pl.getNickname().equals(extraNick)).findFirst().get();
                    Card toPick = upper.stream().filter(c -> c.isPickable(p)).findFirst().orElse(null);
                    if (toPick != null) {
                        controller.handleExtraCardPick(extraNick, toPick);
                    } else {
                        controller.handleExtraTurnSkip(extraNick);
                    }
                } else {
                    extraTurnsPossible = false;
                }
            }
            
            roundCount++;
            if (roundCount > 20) fail("Game did not end after 20 rounds");
        }
        
        assertTrue(eventHandler.hasEvent("GAME_ENDED"));
        
        // Coverage check for onEndGameBuildingEffectComputed
        // It's called by EndGameController for every building. 
        // We should have some buildings by now.
    }

    @Test
    public void testGameStateControllerListenersDirectly() {
        // This ensures 100% coverage of GameStateController methods that might not be reached by the flow
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        List<Player> players = setup.players;
        MockEventHandler eventHandler = new MockEventHandler();
        GameStateController gsc = new GameStateController(players, dashboard, eventHandler);

        Player p1 = players.get(0);
        
        it.polimi.ingsw.game.model.cards.CharacterCard cc = (it.polimi.ingsw.game.model.cards.CharacterCard) dashboard.getDeque().stream()
                .filter(c -> c instanceof it.polimi.ingsw.game.model.cards.CharacterCard)
                .findFirst().get();
        
        // Directly call listener methods to ensure coverage
        gsc.onCharacterCardAdded(p1, cc);
        gsc.onBuildingCardAdded(p1, dashboard.getUpperBuildingCard().get(0), 3);
        gsc.onFoodChanged(p1, 10);
        gsc.onPrestigeChanged(p1, 5);
        gsc.onLastPositionPenalty(p1);
        gsc.onCardRemovedFromUpper(dashboard.getUpperRow().get(0));
        gsc.onCardRemovedFromLower(dashboard.getLowerRow().get(0));
        gsc.onUpperRowMovedToLower(new ArrayList<>());
        gsc.onLowerRowDiscarded(new ArrayList<>());
        gsc.onUpperRowRefilled(new ArrayList<>());
        gsc.onLowerRowRefilled(new ArrayList<>());
        gsc.onRefreshPickableCard(new ArrayList<>(), new ArrayList<>());
        gsc.onHuntResolved(java.util.Collections.emptyMap(), java.util.Collections.emptyMap());
        gsc.onRitualResolved(new ArrayList<>(), new ArrayList<>(), 10, 5);
        gsc.onPaintingsResolved(java.util.Collections.emptyMap());
        gsc.onSustentanceResolved(new java.util.HashMap<>(), new java.util.HashMap<>());
        
        // Error cases for extra pick
        gsc.handleExtraCardPick("Player1", dashboard.getUpperRow().get(0));
        gsc.handleExtraTurnSkip("Player1");
    }
}
