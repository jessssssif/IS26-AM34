package it.polimi.ingsw.utility.factory;

import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.dashboard.PositionCard;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DashboardFactoryTest {

    @Test
    void leaderboardBonusesFollowRules() {
        List<PositionCard> board = DashboardFactory.buildLeaderboard(5);
        assertEquals(3, board.get(0).getFoodBonus());
        assertEquals(1, board.get(1).getFoodBonus());
        assertEquals(-2, board.get(4).getMalus());
    }

    @Test
    void offerTrackIsFilteredByPlayerCount() {
        List<OfferCard> twoPlayers = DashboardFactory.buildOfferTrace(2);
        List<OfferCard> threePlayers = DashboardFactory.buildOfferTrace(3);
        List<OfferCard> fourPlayers = DashboardFactory.buildOfferTrace(4);
        List<OfferCard> fivePlayers = DashboardFactory.buildOfferTrace(5);

        assertEquals(4, twoPlayers.size()); // B,C,D,E
        assertEquals(5, threePlayers.size()); // +G
        assertEquals(6, fourPlayers.size()); // +F
        assertEquals(7, fivePlayers.size()); // A..G
    }
}
