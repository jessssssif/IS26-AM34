package it.polimi.ingsw.game.utility.factory;

import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.PositionCard;
import it.polimi.ingsw.game.model.enums.CardChoice;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for DashboardFactory.
 * Validates the precise initialization of the game board components
 * (Leaderboard, Offer Track) based on the dynamic player count.
 */
class DashboardFactoryTest {
    @ParameterizedTest(name = "Dashboard assembly for {0} players")
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Should successfully initialize all core Dashboard components without nulls")
    void createDashboardInitializesAllComponents(int playerCount) {

        Dashboard dashboard = DashboardFactory.create(playerCount);

        assertAll("Dashboard structural integrity checks",
                () -> assertNotNull(dashboard, "Dashboard instance should never be null"),
                () -> assertEquals(Era.I, dashboard.getCurrentEra(), "The game must always start in Era I"),
                () -> assertNotNull(dashboard.getLeaderboard(), "Leaderboard must be instantiated"),
                () -> assertEquals(playerCount, dashboard.getLeaderboard().size(), "Leaderboard size must exactly match the player count"),
                () -> assertNotNull(dashboard.getOfferTrace(), "Offer track must be instantiated")
        );
    }


    @Nested
    @DisplayName("Leaderboard Bonus Distribution Rules")
    class LeaderboardBonusesTests {

        @Test
        @DisplayName("2 Players: 1st (+1F), 2nd (malus)")
        void leaderboardBonusesForTwoPlayers() {
            List<PositionCard> board = DashboardFactory.buildLeaderboard(2);

            assertEquals(2, board.size());
            assertAll("2-Player bonus rules",
                    () -> assertEquals(1, board.get(0).getFoodBonus(), "1st place should gain 1 food"),
                    () -> assertEquals(-2, board.get(1).getMalus(), "2nd place should have malus"));

        }

        @Test
        @DisplayName("3 Players: 1st (+2F), 2nd (0), 3rd (malus)")
        void leaderboardBonusesThreePlayers() {
            List<PositionCard> board = DashboardFactory.buildLeaderboard(3);

            assertEquals(3, board.size());
            assertAll("3-Player bonus rules",
                    () -> assertEquals(2, board.get(0).getFoodBonus(), "1st place should gain 2 food"),
                    () -> assertEquals(0, board.get(1).getFoodBonus(), "2nd place should have no food bonus"),
                    () -> assertEquals(-2, board.get(2).getMalus(), "3rd place should have mauls")
            );
        }

        @Test
        @DisplayName("4 Players: 1st (+2F), 2nd (+1F), 3rd (0), 4th (malus)")
        void leaderboardBonusesForFourPlayers() {
            List<PositionCard> board = DashboardFactory.buildLeaderboard(4);

            assertEquals(4, board.size());
            assertAll("4-Player bonus rules",
                    () -> assertEquals(2, board.get(0).getFoodBonus(), "1st place should gain 2 food"),
                    () -> assertEquals(1, board.get(1).getFoodBonus(), "2nd place should gain 1 food"),
                    () -> assertEquals(0, board.get(2).getFoodBonus(), "3rd place should have no food bonus"),
                    () -> assertEquals(-2, board.get(3).getMalus(), "4th place should have mauls")
            );
        }

        @Test
        @DisplayName("5 Players: 1st (+3F), 2nd (+1F), 3rd/4th (0), 5th (malus)")
        void leaderboardBonusessForFivePlayers() {
            List<PositionCard> board = DashboardFactory.buildLeaderboard(5);

            assertEquals(5, board.size());
            assertAll("5-Player bonus rules",
                    () -> assertEquals(3, board.get(0).getFoodBonus(), "1st place should gain 3 food"),
                    () -> assertEquals(1, board.get(1).getFoodBonus(), "2nd place should gain 2 food"),
                    () -> assertEquals(0, board.get(2).getFoodBonus(), "3rd place should have no food bonus "),
                    () -> assertEquals(0, board.get(3).getFoodBonus(), "4th place should have no food bonus"),
                    () -> assertEquals(-2, board.get(4).getMalus(), "5th place should have mauls")
            );
        }
    }


    @Nested
    @DisplayName("Offer Track Generation Rules")
    class OfferTrackTests {

        @ParameterizedTest(name = "{0} players -> generates {1} Offer Cards")
        @CsvSource({
                "2, 4", // 2-player game should have 4 cards (B,C,E,F)
                "3, 5", // 3-player game adds D (total 5)
                "4, 6", // 4-player game adds G (total 6)
                "5, 7"  // 5-player game includes all 7 cards (A-G)
        })
        @DisplayName("Offer track size should scale correctly with the number of players")
        void offerTrackIsFilteredByPlayerCount(int playerCount, int expectedSize) {
            List<OfferCard> track = DashboardFactory.buildOfferTrace(playerCount);
            assertEquals(expectedSize, track.size(), "Mismatch in Offer Track capacity");
        }

        @ParameterizedTest(name = "Verify Offer Card {0}: Food={1}, Upper={2}, Lower={3}")
        @CsvSource({
                "0, 3, 0, 0", // Tile A (LetterOrder=0): 3 Food, 0 Upper, 0 Lower
                "1, 0, 0, 1", // Tile B (LetterOrder=1): 0 Food, 0 Upper, 1 Lower
                "2, 0, 1, 0", // Tile C (LetterOrder=2): 0 Food, 1 Upper, 0 Lower
                "3, 0, 0, 2", // Tile D (LetterOrder=3): 0 Food, 0 Upper, 2 Lower
                "4, 0, 1, 1", // Tile E (LetterOrder=4): 0 Food, 1 Upper, 1 Lower
                "5, 0, 2, 0", // Tile F (LetterOrder=5): 0 Food, 2 Upper, 0 Lower
                "6, 0, 2, 1"  // Tile G (LetterOrder=6): 0 Food, 2 Upper, 1 Lower
        })
        @DisplayName("All Offer Cards must exactly match the game balance matrix")
        void allOfferCardsHaveCorrectAttributes(int letterOrder, int expectedFood, int expectedUpper, int expectedLower) {


            List<OfferCard> fivePlayersTrack = DashboardFactory.buildOfferTrace(5);


            OfferCard targetCard = fivePlayersTrack.stream()
                    .filter(o -> o.getLetterOrder() == letterOrder)
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Missing card with LetterOrder: " + letterOrder));


            assertAll("Attribute checks for Card " + letterOrder,
                    () -> assertEquals(expectedFood, targetCard.getFood(), "Food mismatch"),
                    () -> assertEquals(expectedUpper, targetCard.getPicksFromUpper(), "Upper picks mismatch"),
                    () -> assertEquals(expectedLower, targetCard.getPicksFromLower(), "Lower picks mismatch")
            );
        }

        @Test
        @DisplayName("Offer cards flag CardChoice.UP/DOWN according to which rows they grant picks from")
        void offerCardsExposeCardChoiceFlagsForTheirPicks() {
            List<OfferCard> fivePlayersTrack = DashboardFactory.buildOfferTrace(5);

            OfferCard tileA = fivePlayersTrack.stream()
                    .filter(o -> o.getLetterOrder() == 0)
                    .findFirst().orElseThrow();
            OfferCard tileE = fivePlayersTrack.stream()
                    .filter(o -> o.getLetterOrder() == 4)
                    .findFirst().orElseThrow();

            assertAll("Tile A grants no picks → no CardChoice flags",
                    () -> assertFalse(tileA.getChoice().contains(CardChoice.UP),
                            "Tile A has no upper picks, so CardChoice.UP must be absent"),
                    () -> assertFalse(tileA.getChoice().contains(CardChoice.DOWN),
                            "Tile A has no lower picks, so CardChoice.DOWN must be absent")
            );
            assertAll("Tile E grants both upper and lower picks → both CardChoice flags",
                    () -> assertTrue(tileE.getChoice().contains(CardChoice.UP),
                            "Tile E has upper picks, so CardChoice.UP must be present"),
                    () -> assertTrue(tileE.getChoice().contains(CardChoice.DOWN),
                            "Tile E has lower picks, so CardChoice.DOWN must be present")
            );
        }
    }

    @Test
    @DisplayName("Factory helper methods should safely return empty lists instead of nulls")
    void helperMethodsReturnEmptyLists() {
        assertAll("Helper methods safety checks",
                () -> assertTrue(DashboardFactory.buildCardDequeByPlayerCount().isEmpty(), "Generic card deque should be empty"),
                () -> assertTrue(DashboardFactory.buildBuildingCardDequeByPlayerCount().isEmpty(), "Building card deque should be empty")
        );
    }
}