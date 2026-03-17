package it.polimi.ingsw.utility.factory;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.dashboard.PositionCard;

import java.util.ArrayList;
import java.util.List;

/**
 * The {@code DashboardFactory} class is responsible for creating and initializing
 * the components that make up the game dashboard. The layout and number of elements
 * depend on the number of players.
 */
public class DashboardFactory {

    /**
     * Constructs the main structure of the dashboard based on the number of players.
     * This includes leaderboard positions, offer trace, and other card collections.
     *
     * @param playerCount the number of players participating in the game
     * @return a {@code BuildingCard} representing the constructed dashboard (or its main element)
     */
        public static BuildingCard create(int playerCount) {
            Dashboard dashboard = new Dashboard();
            List<PositionCard> leaderboard = buildLeaderboard(playerCount);
            List<OfferCard> offerTrace = buildOfferTrace(playerCount);
            List<Card> deque = null; // to be implemented
            List<BuildingCard> buildingcardsupperow = null ; // to bo implemented

            // TODO : complete construction logic

            return null;

        }

    /**
     * Builds the leaderboard for the game.
     * Each position in the leaderboard corresponds to a {@code PositionCard}
     * created according to its index and the total number of players.
     *
     * @param playerCount the number of players
     * @return a list of {@code PositionCard} representing the leaderboard
     */
    public List<PositionCard> buildLeaderboard(int playerCount) {
        List<PositionCard> deck = new ArrayList<>();

        for (int i = 0; i < playerCount; i++) {
            deck.add(createCardByPosition(i, playerCount));
        }

        return deck;
    }

    /**
     * Builds the offer trace, which is a sequence of {@code OfferCard}s.
     * The number of slots in the trace is determined by the number of players plus two.
     *
     * @param playerCount the number of players
     * @return a list of {@code OfferCard} representing the offer trace
     */
    public static List<OfferCard> buildOfferTrace(int playerCount) {
        List<OfferCard> deck = new ArrayList<>();
        int numslot = playerCount + 2;

        for (int i = 0; i < numslot; i++) {
            deck.add(createOfferCard(i, playerCount));
        }

        return deck;
    }

    public List<Card>buildCardDequeByPlayerCount(){
        return ();
    }
    public List<BuildingCard>buildBuildingCardDequeByPlayerCount() {
        return ();
    }
}

}
