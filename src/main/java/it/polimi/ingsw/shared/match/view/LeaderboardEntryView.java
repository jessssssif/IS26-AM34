package it.polimi.ingsw.shared.match.view;

import java.io.Serializable;

import java.io.Serial;

/**
 * One row in the all-time leaderboard for a given player count.
 */
public record LeaderboardEntryView(
        int    rank,
        String nickname,
        int    prestige,
        int    food,
        String gameDate
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
