package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.enums.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for GameStartController.
 * Validates the color selection logic,conflict handling,
 * and the final transition to the game's active state including resource distribution.
 */
@ExtendWith(MockitoExtension.class)
class GameStartControllerTest {

    @Mock
    private Dashboard mockDashboard;

    @Mock
    private Runnable mockOnGameStarted;

    private GameStartController controller;
    private List<Player> players;


    private void initGameForPlayers(int playerCount) {
        players = new ArrayList<>();
        for (int i = 1; i <= playerCount; i++) {
            players.add(new Player("Player" + i, null));
        }
        controller = new GameStartController(players, mockDashboard, mockOnGameStarted);
    }

    // ── 1. Basic Color Selection Tests ───────────────────────────────────────

    @ParameterizedTest(name = "{0} Players: should handle valid color choice")
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Single player chooses a color: assignment succeeds but game stays pending")
    void shouldHandleValidColorChoice(int playerCount) {
        initGameForPlayers(playerCount);

        // Action: Player 1 chooses RED
        controller.handleColorChoice("Player1", Color.RED);

        // Assert: Color is correctly assigned
        assertEquals(Color.RED, players.get(0).getColor(), "Player1 should be assigned RED");

        // Check the state of other player
        for (int j = 1; j < playerCount; j++) {
            assertNull(players.get(j).getColor(),
                    "Player " + (j + 1) + " was modified prematurely");
        }

        // Assert: Verification that initialization triggers are NOT called yet
        verify(mockDashboard, never()).initializeTurnOrderTile(any());
        verify(mockOnGameStarted, never()).run();
    }

    // ── 2. Conflict and Validation Tests ─────────────────────────────────────

    @ParameterizedTest(name = "{0} Players: should ignore choice if color is already taken")
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Reject duplicate color selection: subsequent players cannot steal colors")
    void shouldIgnoreChoiceIfColorIsAlreadyTaken(int playerCount) {
        initGameForPlayers(playerCount);

        // Setup: Player 1 take BLUE
        controller.handleColorChoice("Player1", Color.BLUE);

        // Action: Player 2 tries to take the same color (BLUE)
        controller.handleColorChoice("Player2", Color.BLUE);

        // Assert: Assignments remain unchanged
        assertEquals(Color.BLUE, players.get(0).getColor(), "Player1 must retain BLUE");
        assertNull(players.get(1).getColor(), "Player2's choice must be ignored due to conflict");

        // Check the state of other player
        for (int j = 2; j < playerCount; j++) {
            assertNull(players.get(j).getColor(),
                    "Player " + (j + 2) + " was modified prematurely");
        }

        verify(mockOnGameStarted, never()).run();
    }

    @ParameterizedTest(name = "{0} Players: should ignore choice for unknown nickname")
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Unknown user validation: requests from non-existent nicknames are discarded")
    void shouldIgnoreChoiceForUnknownNickname(int playerCount) {
        initGameForPlayers(playerCount);

        // Request from a player not present in the current session
        controller.handleColorChoice("GhostPlayer", Color.YELLOW);

        //No legitimate players should be affected
        assertAll("Ensure no legitimate player was modified", () -> {
            for (Player p : players) {
                assertNull(p.getColor(), p.getNickname() + " should remain without a color");
            }
        });

        verify(mockDashboard, never()).initializeTurnOrderTile(any());
    }

    // ── 3. Sequential Isolation and Game Start Trigger ───────────────────────

    @ParameterizedTest(name = "{0} Players: sequential selection check and food distribution")
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Full selection sequence: verify individual isolation, food distribution, and final game trigger")
    void playersChooseColorsSequentially(int playerCount) {

        initGameForPlayers(playerCount);
        Color[] availableColors = Color.values();

        // ── 1. Action & Isolation Check ──
        for (int i = 0; i < playerCount; i++) {
            String currentNickname = "Player" + (i + 1);
            Color chosenColor = availableColors[i];


            controller.handleColorChoice(currentNickname, chosenColor);

            assertEquals(chosenColor, players.get(i).getColor(),
                    currentNickname + " failed to receive assigned color " + chosenColor);


            for (int j = i + 1; j < playerCount; j++) {
                assertNull(players.get(j).getColor(),
                        "Player " + (j + 1) + " was modified prematurely");
            }
        }

        // ── 2. State Verification: Starting Food  ──

        // The master list of food distribution as defined in the controller
        List<Integer> masterFoodList = List.of(2, 3, 3, 4, 4);
        List<Integer> expectedFoodValues = new ArrayList<>(masterFoodList.subList(0, playerCount));

        // Extract actual food
        List<Integer> actualFoodValues = new ArrayList<>();
        for (Player p : players) {
            actualFoodValues.add(p.getFood());
        }

        // Sort for order-agnostic comparison (Handling the shuffle)
        Collections.sort(expectedFoodValues);
        Collections.sort(actualFoodValues);

        assertEquals(expectedFoodValues, actualFoodValues,
                "The distributed starting food does not match the expected rules for " + playerCount + " players.");

        // ── 3. Behavior Verification: Game Start Triggers  ──

        assertAll("Game start triggers and dashboard initialization",
                () -> verify(mockDashboard, times(1)).initializeTurnOrderTile(any()),
                () -> verify(mockOnGameStarted, times(1)).run()
        );
    }

}
