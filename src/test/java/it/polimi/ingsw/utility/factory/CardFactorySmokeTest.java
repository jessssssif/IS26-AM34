package it.polimi.ingsw.utility.factory;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CardFactoryTest {

    private CardFactory factory;

    @BeforeEach
    void setUp() {
        // We use the standard constructor. No Mockito, no fake JSON loaders.
        factory = new CardFactory();
    }

    // ── Player Creation Tests (No JSON required) ───────────────────────────

    @Test
    void buildPlayersCreatesExpectedCountAndNames() {
        List<Player> players = factory.buildPlayers(3);

        assertEquals(3, players.size(), "Should create exactly 3 players");
        assertEquals("Player1", players.get(0).getNickname(), "First player should be Player1");
        assertEquals("Player2", players.get(1).getNickname(), "Second player should be Player2");
        assertEquals("Player3", players.get(2).getNickname(), "Third player should be Player3");

        // Ensure color is null as per the comment in the code
        assertNull(players.get(0).getColor(), "Color should be null initially");
    }

    @Test
    void createPlayersAliasWorksEqually() {
        List<Player> players = factory.createPlayers(4);
        assertEquals(4, players.size(), "Should create exactly 4 players");
        assertEquals("Player4", players.get(3).getNickname(), "Fourth player should be Player4");
    }

    // ── Validation Tests (Fail-Fast logic before JSON loading) ─────────────

    @Test
    void buildBuildingDecksThrowsOnInvalidPlayerCount() {
        // Because we moved the validation to the very top of the method,
        // it will throw these exceptions BEFORE even trying to look for JSON files.
        assertThrows(IllegalArgumentException.class, () -> factory.buildBuildingDecks(1),
                "Should throw exception for 1 player");
        assertThrows(IllegalArgumentException.class, () -> factory.buildBuildingDecks(6),
                "Should throw exception for 6 players");
    }

    // ── Graceful Fallback Tests (When JSON is missing) ─────────────────────

    @Test
    void buildTribalDeckGracefullyHandlesMissingJson() {
        // Without JSON files, the try-catch block should catch the exception,
        // print an error message, and return an empty list without crashing.
        List<Card> deck = factory.buildTribalDeck(3);

        assertNotNull(deck, "Deck should never be null, even if JSON is missing");
        assertTrue(deck.isEmpty(), "Deck should be empty when JSON loading fails");
    }

    @Test
    void buildBuildingDecksGracefullyHandlesMissingJson() {
        // Similarly, the catch block in buildBuildingDecks should return an empty ArrayList.
        List<BuildingCard> deck = factory.buildBuildingDecks(4);

        assertNotNull(deck, "Deck should never be null, even if JSON is missing");
        assertTrue(deck.isEmpty(), "Deck should be empty when JSON loading fails");
    }
}