-- =============================================================
-- MESOS leaderboard schema (MySQL 8+)
--
-- Run on the target MySQL server to install or align the schema:
--   mysql -u root -p < schema.sql
-- or, from inside the mysql client:
--   SOURCE schema.sql;
--
-- La tabella game_results viene droppata e ricreata SOLO se le sue
-- colonne non corrispondono allo schema atteso (es. installazione
-- precedente senza room_id/end_time). Se la tabella e' gia'
-- allineata, i dati esistenti vengono preservati.
--
-- After this the Java side never issues DDL: SqlResultRepository
-- only calls sp_save_result and sp_get_ranking via JDBC.
-- =============================================================

CREATE DATABASE IF NOT EXISTS mesos
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE mesos;

-- Droppa la tabella se esiste con uno schema diverso da quello atteso.
-- Contiamo le colonne attese: se ne mancano si droppa e ricrea.
SET @expected_cols := 8;
SET @actual_cols := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'mesos'
      AND TABLE_NAME = 'game_results'
      AND COLUMN_NAME IN (
                          'id', 'room_id', 'end_time', 'nickname',
                          'prestige', 'food', 'game_date', 'player_count'
        )
);
SET @drop_sql := IF(
            @actual_cols IS NOT NULL AND @actual_cols < @expected_cols,
            'DROP TABLE game_results',
            'DO 0'
                 );
PREPARE stmt FROM @drop_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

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