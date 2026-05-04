package it.polimi.ingsw.client.lobby;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests for {@link ClientLobbyModel#setLastErrorMessage} and
 * {@link ClientLobbyModel#consumeLastErrorMessage}, which are used by
 * the bootstrap to detect a server-side nickname rejection
 * synchronously after a join/create attempt.
 */
class ClientLobbyModelErrorTrackingTest {

    @Test
    void newModelHasNoPendingError() {
        ClientLobbyModel model = new ClientLobbyModel("alice");
        assertNull(model.consumeLastErrorMessage());
    }

    @Test
    void setThenConsumeReturnsTheMessage() {
        ClientLobbyModel model = new ClientLobbyModel("alice");
        model.setLastErrorMessage("Player already in room: alice");
        assertEquals("Player already in room: alice", model.consumeLastErrorMessage());
    }

    @Test
    void consumeClearsTheMessage() {
        ClientLobbyModel model = new ClientLobbyModel("alice");
        model.setLastErrorMessage("Some error");
        model.consumeLastErrorMessage();
        assertNull(model.consumeLastErrorMessage());
    }

    @Test
    void overwritingErrorBeforeConsumeKeepsTheLatest() {
        ClientLobbyModel model = new ClientLobbyModel("alice");
        model.setLastErrorMessage("first error");
        model.setLastErrorMessage("second error");
        assertEquals("second error", model.consumeLastErrorMessage());
    }
}
