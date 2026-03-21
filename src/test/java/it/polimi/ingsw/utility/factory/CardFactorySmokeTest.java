package it.polimi.ingsw.utility.factory;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class CardFactorySmokeTest {

    @Test
    void buildPlayersCreatesExpectedCount() {
        CardFactory factory = new CardFactory();
        List<Player> players = factory.buildPlayers(3);
        assertEquals(3, players.size());
    }

    @Test
    void deckBuildersNeverReturnNullEvenWhenJsonMissing() {
        CardFactory factory = new CardFactory();
        List<Card> tribal = factory.buildTribalDeck(2);
        List<BuildingCard> buildings = factory.buildBuildingDecks(2);

        assertNotNull(tribal);
        assertNotNull(buildings);
    }
}
