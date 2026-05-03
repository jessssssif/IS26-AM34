package it.polimi.ingsw.server.db;

import java.time.LocalDate;

/**
 * Immutable snapshot of one player's result at the end of a game.
 */
public record GameResult(
        String    nickname,
        int       prestige,
        int       food,
        LocalDate gameDate,
        int       playerCount
) {}
