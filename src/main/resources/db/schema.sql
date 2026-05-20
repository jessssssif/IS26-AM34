-- =============================================================
-- MESOS leaderboard schema (MySQL 8+)
--
-- Run once on the target MySQL server:
--   mysql -u root -p < schema.sql
-- or, from inside the mysql client:
--   SOURCE schema.sql;
--
-- After this the Java side never issues DDL: SqlResultRepository
-- only calls sp_save_result and sp_get_ranking via JDBC.
-- =============================================================

CREATE DATABASE IF NOT EXISTS mesos
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE mesos;

CREATE TABLE IF NOT EXISTS game_results (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    room_id      VARCHAR(64),
    end_time     VARCHAR(32),
    nickname     VARCHAR(100) NOT NULL,
    prestige     INT          NOT NULL,
    food         INT          NOT NULL,
    game_date    DATE         NOT NULL,
    player_count INT          NOT NULL,
    INDEX idx_ranking (player_count, prestige, food)
);

DROP PROCEDURE IF EXISTS sp_save_result;
DROP PROCEDURE IF EXISTS sp_get_ranking;

DELIMITER //

CREATE PROCEDURE sp_save_result(
    IN p_room_id      VARCHAR(64),
    IN p_end_time     VARCHAR(32),
    IN p_nickname     VARCHAR(100),
    IN p_prestige     INT,
    IN p_food         INT,
    IN p_game_date    DATE,
    IN p_player_count INT
)
BEGIN
    INSERT INTO game_results
        (room_id, end_time, nickname, prestige, food, game_date, player_count)
    VALUES
        (p_room_id, p_end_time, p_nickname, p_prestige, p_food, p_game_date, p_player_count);
END //

CREATE PROCEDURE sp_get_ranking(IN p_player_count INT)
BEGIN
    SELECT
        nickname,
        prestige,
        food,
        game_date,
        RANK() OVER (ORDER BY prestige DESC, food DESC) AS rank_pos
    FROM game_results
    WHERE player_count = p_player_count
    ORDER BY prestige DESC, food DESC;
END //

DELIMITER ;
