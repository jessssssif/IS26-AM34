package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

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
        view.flushPendingRender();

        String text = output.toString();
        // The TURN_ACTION command line uses positional pick syntax now.
        assertTrue(text.contains("pick <upper|lower> <position>"));
        assertTrue(text.contains("end"));
        assertFalse(text.contains("color <RED|BLUE|BLACK|YELLOW|WHITE>"));
    }

    @Test
    void defaultRenderIsLean() {
        // The default render is intentionally lean: turn order and tiles
        // are always present; upper/lower rows and per-player details are
        // accessible via "show upper|lower|me|<nickname>" instead of
        // being dumped on every event burst. This test pins that contract.
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        CliClientView view = new CliClientView(
                new ByteArrayInputStream(new byte[0]),
                new PrintStream(output)
        );

        ClientMatchModel gameModel = new ClientMatchModel("alice");
        gameModel.setTurnOrder(List.of(
                new TurnOrderEntryView(1, "alice", "RED", 2),
                new TurnOrderEntryView(2, "bob", "BLUE", 3)
        ));
        gameModel.setInteractionState(ClientMatchModel.InteractionState.WAITING);

        InfoListener noOpInfo = new InfoListener() {
            @Override public void onInfo(String message) { /* no-op */ }
            @Override public void onError(String message) { /* no-op */ }
        };
        ClientMatchEventApplier applier = new ClientMatchEventApplier(gameModel, noOpInfo);

        CardView bobHunter = new CardView("HUNTER", "CHARACTER", "I", null, null, Map.of("meal", "true"));
        CardView bobBuilding = new CardView("RITUAL_SHIELD", "BUILDING", "II", 3, null, Map.of("effect", "shield"));
        applier.notifyCharacterAdded("bob", "HUNTER", bobHunter, 4);
        applier.notifyBuildingAdded("bob", "RITUAL_SHIELD", bobBuilding, 3, 1);
        applier.notifyPrestigeChanged("bob", 6);

        CardView dashboardCard = new CardView("CONSTRUCTOR", "CHARACTER", "I", null, null,
                new LinkedHashMap<>(Map.of("playersNumber", "2", "discount", "1")));
        gameModel.setBoardDisplay(List.of(dashboardCard), List.of());
        gameModel.setPickableCards(List.of(dashboardCard), List.of());

        view.renderGame(gameModel);
        view.flushPendingRender();

        String text = output.toString();
        // Always-on sections:
        assertTrue(text.contains("Turn order:"), "Turn order should always be visible");
        assertTrue(text.contains("alice"));
        assertTrue(text.contains("bob"));
        // On-demand sections (must NOT be in default render):
        assertFalse(text.contains("Players snapshot:"),
                "Players snapshot must be off by default — accessed via 'show me' / 'show <nick>'");
        assertFalse(text.contains("Upper row"),
                "Upper row must be off by default — accessed via 'show upper'");
        assertFalse(text.contains("Lower row"),
                "Lower row must be off by default — accessed via 'show lower'");
        assertFalse(text.contains("CONSTRUCTOR [CHARACTER"),
                "Board card details must be off the default render");
        // Help line should advertise the show variants:
        assertTrue(text.contains("show <upper|lower|tiles|me|<nickname>>"));
    }

    @Test
    void gameShowsTileActionsForOfferTrack() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        CliClientView view = new CliClientView(
                new ByteArrayInputStream(new byte[0]),
                new PrintStream(output)
        );

        ClientMatchModel gameModel = new ClientMatchModel("alice");
        gameModel.setInteractionState(ClientMatchModel.InteractionState.WAITING);
        gameModel.setAvailableOfferTiles(List.of(
                new OfferTileView(0, "A", true, null, 2, 1, 0),
                new OfferTileView(1, "B", true, null, 0, 0, 3)
        ));

        view.renderGame(gameModel);
        view.flushPendingRender();

        String text = output.toString();
        assertTrue(text.contains("Offer track tiles:"));
        assertTrue(text.contains("action: pick upper=2, lower=1"));
        assertTrue(text.contains("action: gain food=3"));
    }

    @Test
    void gameShowsCorrectTurnOrderSlotEffectsForTwoPlayers() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        CliClientView view = new CliClientView(
                new ByteArrayInputStream(new byte[0]),
                new PrintStream(output)
        );

        ClientMatchModel gameModel = new ClientMatchModel("alice");
        gameModel.setTurnOrder(List.of(
                new TurnOrderEntryView(1, "alice", "RED", 2),
                new TurnOrderEntryView(2, "bob", "BLUE", 3)
        ));
        gameModel.setInteractionState(ClientMatchModel.InteractionState.WAITING);

        view.renderGame(gameModel);
        view.flushPendingRender();
        String text = output.toString();

        assertTrue(text.contains("slot effect: +1 food"));
        assertTrue(text.contains("slot effect: last: pay 1 food or lose 2 PP"));
    }
}
