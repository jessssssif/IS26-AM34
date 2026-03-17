package it.polimi.ingsw.utility.factory;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.Card;

import java.util.List;
/**
 * Factory class responsible for initializing and constructing various game components
 * such as card decks and player lists based on the game configuration.
 */

public class CardFactory {
    /**
     * Builds the tribal deck based on the number of players in the game.
     *
     * @param playerCount the total number of players, used to determine deck composition.
     * @return a list containing all constructed tribal cards.
     */
    public static List<Card> buildTribalDeck(int playerCount) {
        // TODO implementation
        return null;
    }

    /**
     * Constructs the building decks according to the specified player count.
     *
     * @param playerCount the total number of players in the game session.
     */
    public void buildBuildingDecks(int playerCount){
        // TODO implementation
    }
    /**
     * Creates and initializes the list of players for the game.
     * * @param playerCount the number of players to be created.
     * @return a list of initialized Player objects.
     */
    public static List<Player> createPlayers(int playerCount) {
        // I've added the missing method name "createPlayers" and return type "Player"
        // TODO: Implementation
        return null;
    }


}
