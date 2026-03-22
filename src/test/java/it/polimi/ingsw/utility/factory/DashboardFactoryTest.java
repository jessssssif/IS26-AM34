package it.polimi.ingsw.utility.factory;

import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.dashboard.PositionCard;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DashboardFactoryTest {

    @Test
    void createDashboardInitializesAllComponents() {
        // Tests if the entire Dashboard is correctly assembled to prevent NullPointerExceptions
        Dashboard dashboard = DashboardFactory.create(4);

        assertNotNull(dashboard, "Dashboard should not be null");
        assertEquals(Era.I, dashboard.getCurrentEra(), "Initial era should be Era.I");
        assertNotNull(dashboard.getLeaderboard(), "Leaderboard should not be null");
        assertEquals(4, dashboard.getLeaderboard().size(), "Leaderboard size for 4 players should be 4");
        assertNotNull(dashboard.getOfferTrace(), "Offer trace should not be null");
    }

    @Test
    void leaderboardBonusesFollowRulesForTwoPlayers() {
        List<PositionCard> board = DashboardFactory.buildLeaderboard(2);
        assertEquals(2, board.size());

        // 1st place: +1 food
        assertEquals(1, board.get(0).getFoodBonus());
        // 2nd place: penalty (-1 food, -2 prestige)
        assertEquals(-1, board.get(1).getFoodBonus());
        assertEquals(-2, board.get(1).getMalus());
    }

    @Test
    void leaderboardBonusesFollowRulesForThreePlayers() {
        List<PositionCard> board = DashboardFactory.buildLeaderboard(3);
        assertEquals(3, board.size());

        // 1st place: +2 food
        assertEquals(2, board.get(0).getFoodBonus());
        // 2nd place: no bonus
        assertEquals(0, board.get(1).getFoodBonus());
        // 3rd place: penalty
        assertEquals(-2, board.get(2).getMalus());
    }

    @Test
    void leaderboardBonusesFollowRulesForFourPlayers() {
        List<PositionCard> board = DashboardFactory.buildLeaderboard(4);
        assertEquals(4, board.size());

        // 1st place: +2 food
        assertEquals(2, board.get(0).getFoodBonus());
        // 2nd place: +1 food
        assertEquals(1, board.get(1).getFoodBonus());
        // 3rd place: no bonus
        assertEquals(0, board.get(2).getFoodBonus());
        // 4th place: penalty
        assertEquals(-2, board.get(3).getMalus());
    }

    @Test
    void leaderboardBonusesFollowRulesForFivePlayers() {
        List<PositionCard> board = DashboardFactory.buildLeaderboard(5);
        assertEquals(5, board.size());

        // 1st place: +3 food
        assertEquals(3, board.get(0).getFoodBonus());
        // 2nd place: +1 food
        assertEquals(1, board.get(1).getFoodBonus());
        // 3rd & 4th place: no bonus
        assertEquals(0, board.get(2).getFoodBonus());
        assertEquals(0, board.get(3).getFoodBonus());
        // 5th place: penalty
        assertEquals(-1, board.get(4).getFoodBonus());
        assertEquals(-2, board.get(4).getMalus());
    }

    @Test
    void offerTrackIsFilteredByPlayerCountAndContentsAreCorrect() {
        List<OfferCard> twoPlayers = DashboardFactory.buildOfferTrace(2);
        List<OfferCard> threePlayers = DashboardFactory.buildOfferTrace(3);
        List<OfferCard> fourPlayers = DashboardFactory.buildOfferTrace(4);
        List<OfferCard> fivePlayers = DashboardFactory.buildOfferTrace(5);

        // 1. Verify filtering logic (size check)
        assertEquals(4, twoPlayers.size(), "2-player game should have 4 cards (B,C,E,F)");
        assertEquals(5, threePlayers.size(), "3-player game adds D, total 5");
        assertEquals(6, fourPlayers.size(), "4-player game adds G, total 6");
        assertEquals(7, fivePlayers.size(), "5-player game includes all 7 cards A-G");

        // 2. Verify parameter order fix (deep content check)

        // Test Tile A (LetterOrder = 0)
        OfferCard tileA = fivePlayers.stream().filter(o -> o.getLetterOrder() == 0).findFirst().orElseThrow();
        assertEquals(3, tileA.getFood(), "Tile A should give 3 food");
        assertEquals(0, tileA.getPicksFromUpper(), "Tile A picks from upper should be 0");
        assertEquals(0, tileA.getPicksFromLower(), "Tile A picks from lower should be 0");

        // Test Tile E (LetterOrder = 4)
        OfferCard tileE = fivePlayers.stream().filter(o -> o.getLetterOrder() == 4).findFirst().orElseThrow();
        assertEquals(0, tileE.getFood(), "Tile E should not give food");
        assertEquals(1, tileE.getPicksFromUpper(), "Tile E picks from upper should be 1");
        assertEquals(1, tileE.getPicksFromLower(), "Tile E picks from lower should be 1");
    }

    @Test
    void helperMethodsReturnEmptyLists() {
        // Verify helper methods safely return non-null empty lists
        assertTrue(DashboardFactory.buildCardDequeByPlayerCount().isEmpty());
        assertTrue(DashboardFactory.buildBuildingCardDequeByPlayerCount().isEmpty());
    }
}