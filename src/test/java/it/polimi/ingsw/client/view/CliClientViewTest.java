package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.LinkedHashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CliClientViewTest {

    @Test
    void lobbyShowsOnlyLobbyCreationCommandsWhenNotInRoom() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        CliClientView view = new CliClientView(
                new ByteArrayInputStream(new byte[0]),
                new PrintStream(output)
        );
        ClientLobbyModel model = new ClientLobbyModel("alice");

        view.renderLobby(model);

        String text = output.toString();
        assertTrue(text.contains("create <2-5>"));
        assertTrue(text.contains("join <roomId>"));
        assertFalse(text.contains("ready on"));
    }

    @Test
    void lobbyShowsStartOnlyWhenHostCanStart() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        CliClientView view = new CliClientView(
                new ByteArrayInputStream(new byte[0]),
                new PrintStream(output)
        );
        ClientLobbyModel model = new ClientLobbyModel("alice");
        RoomSummaryView room = new RoomSummaryView(
                new RoomId("room-1"),
                "alice",
                3,
                2,
                2,
                RoomState.OPEN,
                List.of(
                        new RoomPlayerView("alice", true, true),
                        new RoomPlayerView("bob", false, true)
                )
        );
        model.onRoomUpdated(room);
        model.setCurrentRoom(room.roomId());

        view.renderLobby(model);

        String text = output.toString();
        assertTrue(text.contains("start"));
        assertTrue(text.contains("ready off"));
        assertFalse(text.contains("join <roomId>"));
    }

    @Test
    void gameShowsTurnCommandsOnlyDuringTurnAction() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        CliClientView view = new CliClientView(
                new ByteArrayInputStream(new byte[0]),
                new PrintStream(output)
        );
        ClientMatchModel gameModel = new ClientMatchModel("alice");
        gameModel.setInteractionState(ClientMatchModel.InteractionState.TURN_ACTION);
        // Build minimal CardView snapshots — the renderer only needs
        // name and kind for the assertions in this test.
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", null, null, new LinkedHashMap<>());
        CardView shaman = new CardView("SHAMAN", "CHARACTER", "I", null, null, new LinkedHashMap<>());
        gameModel.setPickableCards(List.of(hunter), List.of(shaman));

        view.renderGame(gameModel);

        String text = output.toString();
        // The TURN_ACTION command line uses positional pick syntax now.
        assertTrue(text.contains("pick <upper|lower> <position>"));
        assertTrue(text.contains("end"));
        assertFalse(text.contains("color <RED|BLUE|BLACK|YELLOW|WHITE>"));
    }
}
