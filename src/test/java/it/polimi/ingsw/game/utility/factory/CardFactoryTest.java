package it.polimi.ingsw.game.utility.factory;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.json.JsonLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for CardFactory.
 * Validates player creation, exact card dealing matrix constraints,
 * dynamic deck filtering, ordering, and resilient failure handling.
 */
class CardFactoryTest {
    private CardFactory factory;

    @BeforeEach
    void setUp() {

        factory = new CardFactory();
    }

    // ── 1. Player Creation Tests ─────────────────────────────────────────────

    @ParameterizedTest(name = "Validating player creation for {0} players")
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("The list of player must be build by number of player")
    void buildPlayersByPlayerCount(int count) {

        // Generate the player list based on the current parameterized count
        List<Player> players = factory.buildPlayers(count);

        //Verify if the total size matches the requested count
        assertEquals(count, players.size(), "Should create exactly " + count + " players");

        //check the initial state of all players:index correct and non color assigned
        assertAll("Verify initial state of all players", () -> {
            for (int i = 0; i < count; i++) {
                // Extract current player and calculate their expected number (1-based index)
                Player p = players.get(i);
                int playerNumber = i + 1;

                // Verify the nickname follows the sequential "PlayerX" format
                assertEquals("Player" + playerNumber, p.getNickname(), "Name mismatch at index " + i);

                // Verify the color is null because assignment happens later in the GameStart phase
                assertNull(p.getColor(), "Color must be null before GameStart phase");
            }
        });
    }

    // ── 2. Happy Path Tests (With Real JSON Data) ────────────────────────────

    @ParameterizedTest(name = "Validating tribal deck creation for {0} player")
    @ValueSource(ints = {2, 3, 4, 5})
    void buildTribalDeckByPlayerCount(int playerCount) {

        //Request a tribal deck using real JSON data for the given player count
        List<Card> deck = factory.buildTribalDeck(playerCount);

        //Ensure the JSON loader actually found and parsed data
        assertFalse(deck.isEmpty(), "Deck should not be empty with real JSON");

        // Flag to track if we actually processed any character cards
        boolean hasCharacterCards = false;

        // Exclusion Check: Iterate through every single card in the generated deck
        for (Card card : deck) {
            // We only need to validate availability limits for Character cards
            if (card.getCardType() == CardType.CHARACTER) {
                CharacterCard charCard = (CharacterCard) card;
                hasCharacterCards = true;

                // If the card is in the deck, it MUST be matched for this player count
                assertTrue(charCard.isAvailableFor(playerCount),
                        String.format("Character card not allowed for %d players: %s", playerCount, charCard));
            }
        }

        // Inclusion Check: Guarantee the filtering logic didn't accidentally delete ALL character
        assertTrue(hasCharacterCards, "The deck should contain Character cards.");
    }


    @ParameterizedTest(name = "{0} players -> Era I, Era II, Era III")
    @CsvSource({"2, 1, 2, 3", "3, 2, 2, 4", "4, 2, 3, 4", "5, 2, 3, 5"})
    @DisplayName("Building deck should build by the rule based on player")
    void buildBuildingDecks(int players, int expectedEra1, int expectedEra2, int expectedEra3) {

        //Generate the building decks
        Map<Era, List<BuildingCard>> decks = factory.buildBuildingDecks(players);

        //Verify the accuracy of the building cards across all eras.
        assertAll("Verify exact card counts per Era",
                // Check if Era I card count matches the expected number from CsvSource
                () -> assertEquals(expectedEra1, decks.get(Era.I).size()),
                // Check Era II
                () -> assertEquals(expectedEra2, decks.get(Era.II).size()),
                // Check Era III
                () -> assertEquals(expectedEra3, decks.get(Era.III).size())
        );
    }

    // ── 3. Exception & Edge Case Tests ───────────────────────────────────────

    @ParameterizedTest(name = "Rejecting invalid player count: {0}")
    @ValueSource(ints = {-1, 0, 1, 6, 10})
    void buildBuildingDecksThrowsOnInvalidPlayerCount(int invalidCount) {
        //The factory must "fail fast" and reject out-of-bounds player numbers
        assertThrows(IllegalArgumentException.class, () -> factory.buildBuildingDecks(invalidCount));
    }

    @Test
    @DisplayName("Tribal deck should throw IllegalStateException if JSON parsing fails")
    void buildTribalDeckThrowsWhenJsonIsMissing() throws Exception { // Added throws Exception
        JsonLoader brokenLoader = Mockito.mock(JsonLoader.class);
        Mockito.when(brokenLoader.loadCharacters(Mockito.anyString()))
                .thenThrow(new RuntimeException("JSON Error"));

        CardFactory faultyFactory = new CardFactory(brokenLoader);

        assertThrows(IllegalStateException.class, () -> faultyFactory.buildTribalDeck(3));
    }

    @Test
    @DisplayName("Building decks should throw IllegalStateException if JSON parsing fails")
    void buildBuildingDecksThrowsWhenJsonIsMissing() throws Exception { // Added throws Exception
        JsonLoader brokenLoader = Mockito.mock(JsonLoader.class);
        Mockito.when(brokenLoader.loadBuildings(Mockito.anyString()))
                .thenThrow(new RuntimeException("IO Error"));

        CardFactory faultyFactory = new CardFactory(brokenLoader);


        assertThrows(IllegalStateException.class, () -> faultyFactory.buildBuildingDecks(3));
    }

    // ── 4. Deck Ordering & Sequence Tests (New!) ────────────────────────────


    @ParameterizedTest(name = "Tribal deck must be strictly ordered by Era for {0} players")
    @ValueSource(ints = {2, 3, 4, 5})
    void tribalDeckFollowsEraSequence(int playerCount) {
        List<Card> deck = factory.buildTribalDeck(playerCount);
        int lastEraNumber = 0;

        for (Card card : deck) {
            int currentEraNumber = card.getEra().toNumber();

            // Verify the deck is strictly sorted in ascending Era order (e.g., I -> II -> III -> X)
            assertTrue(currentEraNumber >= lastEraNumber,
                    String.format("Sequence error: Era %s found after a card with a higher era number!", card.getEra()));

            lastEraNumber = currentEraNumber;
        }
    }

    @Test
    @DisplayName("Each building deck list must contain only cards of its specific Era")
    void buildingDecksAreCorrectlyCategorized() {
        Map<Era, List<BuildingCard>> decks = factory.buildBuildingDecks(4);

        // Iterate through each Era's deck and verify every card matches the expected Era label
        decks.forEach((era, cardList) -> {
            for (BuildingCard card : cardList) {
                assertEquals(era, card.getEra(),
                        String.format("Sequence error: Found %s card in %s deck.", card.getEra(), era));
            }
        });
    }

    @Test
    @DisplayName("Compatibility check: createPlayers alias")
    void createPlayersAliasCheck() {
        // Ensure the legacy alias method functions correctly
        assertEquals(2, factory.createPlayers(2).size());
    }

    @Test
    @DisplayName("Sanity check: Default constructor coverage")
    void defaultConstructorCoverage() {
        // Verify default instantiation succeeds without exceptions
        new CardFactory();
    }
}