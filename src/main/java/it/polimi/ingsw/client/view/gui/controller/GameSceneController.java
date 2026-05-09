package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.factory.CardFactory;

import java.util.*;

public class GameSceneController {
    private int playerCount;
    private List<Card> upperRowCards = new ArrayList<>();
    private List<Card> lowerRowCards = new ArrayList<>();
    private List<BuildingCard> availableBuildings = new ArrayList<>();
    private final CardFactory factory = new CardFactory();

    // --- NEW: Player Data Structure for UI Mocking ---
    public static class MockPlayer {
        public String name;
        public int food;
        public int prestige;
        public Map<CharacterType, Integer> handIcons = new EnumMap<>(CharacterType.class);

        public MockPlayer(String name, int food, int prestige) {
            this.name = name;
            this.food = food;
            this.prestige = prestige;
        }

        public void addCardIcon(CharacterType type, int count) {
            handIcons.put(type, count);
        }
    }

    private MockPlayer myPlayer;
    private List<MockPlayer> opponents = new ArrayList<>();

    /**
     * Initializes the game with mock data for testing the UI layout.
     * In the real application, this data will be fetched from the actual Model (Dashboard).
     * * @param playerCount The number of players in the game.
     */
    public void initializeMockGame(int playerCount) {
        this.playerCount = playerCount;

        List<Card> tribalDeck = factory.buildTribalDeck(playerCount);
        int lowerCount = playerCount + 1;
        int upperCount = playerCount + 4;

        // Draw cards for the lower and upper rows
        for (int i = 0; i < lowerCount && i < tribalDeck.size(); i++) lowerRowCards.add(tribalDeck.get(i));
        for (int i = lowerCount; i < (lowerCount + upperCount) && i < tribalDeck.size(); i++) upperRowCards.add(tribalDeck.get(i));

        // Fetch available buildings for the current Era
        Map<Era, List<BuildingCard>> buildingDecks = factory.buildBuildingDecks(playerCount);
        if (buildingDecks.containsKey(Era.I)) availableBuildings.addAll(buildingDecks.get(Era.I));

        // --- Initialize Hand and Opponent Data ---
        myPlayer = new MockPlayer("PLAYER 1 (YOU)", 12, 5);
        myPlayer.addCardIcon(CharacterType.HUNTER, 2);
        myPlayer.addCardIcon(CharacterType.SHAMAN, 1);
        myPlayer.addCardIcon(CharacterType.INVENTOR, 1);

        for (int i = 2; i <= playerCount; i++) {
            MockPlayer opp = new MockPlayer("PLAYER " + i, 8, 2);
            opp.addCardIcon(CharacterType.CONSTRUCTOR, 1);
            opp.addCardIcon(CharacterType.PICKER, 2); // Assuming PICKER represents the Gatherer
            opponents.add(opp);
        }
    }

    /**
     * Fixed OfferCard logic: Simulates the LeadBoardFactory behavior.
     * Note: In the final version, you should retrieve this directly from the model
     * using something like dashboard.getOfferTrack().
     * * @return A list of strings representing the available offer positions.
     */
    public List<String> getOfferPositions() {
        // A 4-player game typically has 5 offer slots (A, B, C, D, E)
        if (playerCount == 4) return List.of("A", "B", "C", "D", "E");
        // A 3-player game typically has 4 offer slots
        if (playerCount == 3) return List.of("A", "B", "C", "D");
        // 2-player game default
        return List.of("A", "B", "C");
    }

    public int getPlayerCount() { return playerCount; }
    public List<BuildingCard> getAvailableBuildings() { return availableBuildings; }
    public List<Card> getUpperRowCards() { return upperRowCards; }
    public List<Card> getLowerRowCards() { return lowerRowCards; }

    public MockPlayer getMyPlayer() { return myPlayer; }
    public List<MockPlayer> getOpponents() { return opponents; }

    /**
     * Handles the event when a player clicks on a card in the GUI.
     * * @param cardId The string representation or ID of the selected card.
     */
    public void handleCardSelection(String cardId) {
        System.out.println("ACTION: Player clicked on: " + cardId);
        // Future implementation: send a network message or update the Model here
    }
}