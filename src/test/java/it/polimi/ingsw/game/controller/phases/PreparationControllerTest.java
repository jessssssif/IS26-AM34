package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests responsible for verifying the game preparation phase (PreparationController).
 * Focus: parameter precondition validation, component instantiation integrity,
 * and initial pure state validation.
 */
class PreparationControllerTest {

    /**
     * Core test: verifies the complete preparation flow with valid player counts.
     * Uses parameterized testing to automatically cover 2, 3, 4, and 5 player games.
     */
    @ParameterizedTest(name = "Verifying game preparation for {0} players")
    @ValueSource(ints = {2, 3, 4, 5})
    void shouldPrepareGameForValidPlayerCounts(int playerCount) {

        PreparationController controller = new PreparationController(playerCount);

        PreparationController.GameSetup setup = controller.prepare();

        //Verification and initial pure state

        // Basic non-null validation (Sanity Checks)
        assertNotNull(setup, "The returned GameSetup object must never be null");
        assertNotNull(setup.dashboard, "The Dashboard instance should not be null");
        assertNotNull(setup.players, "The player list should not be null");

        // Verify the "pure state" preconditions right after initialization
        assertAll("[Pure State Validation] Ensure players are not prematurely assigned resources",
                () -> assertEquals(playerCount, setup.players.size(), "The total number of generated players must exactly match: " + playerCount),
                () -> {
                    for (int i = 0; i < setup.players.size(); i++) {
                        Player p = setup.players.get(i);
                        // Ensure newly created players are "clean"
                        assertEquals(0, p.getFood(), "[Pure Precondition] At the end of preparation, food for player at index " + i + " must be 0");
                        assertNull(p.getColor(), "[Pure Precondition] At the end of preparation, player at index " + i + " should not hold a color");
                    }
                }
        );

        //Verify the logic of the Dashboard (Lower & Upper Rows)
        Dashboard dashboard = setup.dashboard;
        assertAll("Verify the lower row and upper row",
                // Verify lower row: player count + 1
                () -> assertNotNull(dashboard.getLowerRow(), "Lower Row should not be null"),
                () -> assertEquals(playerCount + 1, dashboard.getLowerRow().size(),
                        "Incorrect initial deal count for Lower Row! Expected: " + (playerCount + 1)),

                // Verify upper row: player count + 4
                () -> assertNotNull(dashboard.getUpperRow(), "Upper Row should not be null"),
                () -> assertEquals(playerCount + 4, dashboard.getUpperRow().size(),
                        "Incorrect initial deal count for Upper Row! Expected: " + (playerCount + 4))
        );

        // Verify the Building Decks setup
        assertAll(" Verify Building Decks and Era I distribution",

                () -> assertNotNull(dashboard.getUpperRowTotal(), "Upper row total should not be null"),


                () -> assertTrue(dashboard.getUpperRowTotal().size() > dashboard.getUpperRow().size(),
                        "Era I building cards should have been successfully injected and moved to the upper row.")
        );
    }


    @Test
    void shouldFailFastWhenPreconditionsAreViolated() {
        int invalidPlayerCount = 99; // Clearly out of the 2-5 range

        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            PreparationController controller = new PreparationController(invalidPlayerCount);
            controller.prepare();
        }, "[Precondition Violation] When passing " + invalidPlayerCount + " players, the system must throw an IllegalArgumentException to protect itself");
    }
}