package it.polimi.ingsw.client.transport;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.lobby.ClientLobbyEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.view.ClientView;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.ArrayList;

class ClientEventRouterTest {

    @Test
    void decodesTcpStyleMapPayloadsWithoutCrashing() {
        ClientLobbyModel lobbyModel = new ClientLobbyModel("alice");
        ClientMatchModel gameModel = new ClientMatchModel("alice");
        CapturingView view = new CapturingView();

        ClientLobbyEventApplier lobbyAdapter = new ClientLobbyEventApplier(lobbyModel, new it.polimi.ingsw.client.match.ClientMatchModel("test"), view);
        ClientMatchEventApplier gameAdapter = new ClientMatchEventApplier(gameModel, view);
        ClientEventRouter dispatcher = new ClientEventRouter(gameAdapter, lobbyAdapter);

        dispatcher.dispatchEvent(new NetworkResponse(
                "ROOM_CREATED",
                null,
                null,
                Map.of("room", Map.of(
                        "roomId", "room-1",
                        "ownerNickname", "alice",
                        "targetPlayers", 3,
                        "connectedPlayers", 1,
                        "minimumPlayersToStart", 2,
                        "state", "OPEN",
                        "players", List.of(Map.of("nickname", "alice", "host", true, "ready", false))
                ))
        ));

        assertEquals("room-1", lobbyModel.getCurrentRoom().value());

        dispatcher.dispatchEvent(new NetworkResponse(
                "PREPARATION_COMPLETE",
                null,
                new RoomId("room-1"),
                Map.of(
                        "playerCount", 2,
                        "players", List.of(
                                Map.of("nickname", "alice", "food", 3),
                                Map.of("nickname", "bob", "food", 3)
                        ),
                        "upperRow", 6,
                        "lowerRow", 3
                )
        ));
        assertEquals(ClientMatchModel.InteractionState.CHOOSING_COLOR, gameModel.getInteractionState());

        dispatcher.dispatchEvent(new NetworkResponse(
                "GAME_STARTED",
                null,
                new RoomId("room-1"),
                Map.of("turnOrder", List.of(
                        Map.of("position", 1, "nickname", "alice", "color", "RED", "food", 3),
                        Map.of("position", 2, "nickname", "bob", "color", "BLUE", "food", 3)
                ))
        ));
        assertEquals(2, gameModel.getTurnOrder().size());

        dispatcher.dispatchEvent(new NetworkResponse(
                "CARD_PICKED",
                "alice",
                new RoomId("room-1"),
                Map.of("card", "HUNTER", "food", 4, "prestige", 1)
        ));
        assertEquals(4, gameModel.getFood());
        assertEquals(1, gameModel.getPrestige());

        dispatcher.dispatchEvent(new NetworkResponse(
                "GAME_ENDED",
                null,
                new RoomId("room-1"),
                Map.of("scores", List.of(Map.of("nickname", "alice", "prestige", 12)))
        ));
        assertEquals(1, gameModel.getFinalScores().size());
        assertEquals(ClientMatchModel.InteractionState.GAME_ENDED, gameModel.getInteractionState());
        assertTrue(view.errors.isEmpty());
    }

    @Test
    void malformedKnownEventIsReportedAsClientError() {
        ClientLobbyModel lobbyModel = new ClientLobbyModel("alice");
        ClientMatchModel gameModel = new ClientMatchModel("alice");
        CapturingView view = new CapturingView();

        ClientLobbyEventApplier lobbyAdapter = new ClientLobbyEventApplier(lobbyModel, new it.polimi.ingsw.client.match.ClientMatchModel("test"), view);
        ClientMatchEventApplier gameAdapter = new ClientMatchEventApplier(gameModel, view);
        ClientEventRouter dispatcher = new ClientEventRouter(gameAdapter, lobbyAdapter);

        dispatcher.dispatchEvent(new NetworkResponse("ROOM_JOINED", "alice", null, Map.of()));

        assertFalse(view.errors.isEmpty());
        assertTrue(view.errors.get(0).contains("Malformed event"));
    }

    @Test
    void roundEventsResolvingAccumulatesBlocksAndPausesUntilAck() {
        ClientLobbyModel lobbyModel = new ClientLobbyModel("alice");
        ClientMatchModel gameModel = new ClientMatchModel("alice");
        CapturingView view = new CapturingView();
        ClientLobbyEventApplier lobbyAdapter =
                new ClientLobbyEventApplier(lobbyModel, new ClientMatchModel("alice"), view);
        ClientMatchEventApplier gameAdapter = new ClientMatchEventApplier(gameModel, view);
        ClientEventRouter dispatcher = new ClientEventRouter(gameAdapter, lobbyAdapter);

        dispatcher.dispatchEvent(new NetworkResponse("RESOLVING_ROUND_EVENTS", null, null, Map.of()));

        assertEquals(ClientMatchModel.InteractionState.WAITING_NEXT_ROUND_ACK,
                gameModel.getInteractionState());
        assertTrue(gameModel.getEventOverlayBlocks().isEmpty());

        dispatcher.dispatchEvent(new NetworkResponse("HUNT_RESOLVED", null, null,
                Map.of("results", List.of(
                        Map.of("nickname", "alice", "food", 2, "prestige", 4),
                        Map.of("nickname", "bob",   "food", 0, "prestige", 0)))));
        dispatcher.dispatchEvent(new NetworkResponse("SUSTENTANCE_RESOLVED", null, null,
                Map.of("results", List.of(
                        Map.of("nickname", "alice", "foodPaid", 3, "prestigeLost", 0),
                        Map.of("nickname", "bob",   "foodPaid", 2, "prestigeLost", 4)))));

        List<ClientMatchModel.EventBlock> blocks = gameModel.getEventOverlayBlocks();
        assertEquals(2, blocks.size());
        assertEquals("Hunt", blocks.get(0).title());
        assertEquals(1, blocks.get(0).lines().size(), "bob with 0/0 effect must be skipped");
        assertEquals("alice → +2 food, +4 PP", blocks.get(0).lines().get(0));
        assertEquals("Sustentance", blocks.get(1).title());
        assertEquals(2, blocks.get(1).lines().size());
        assertEquals("alice → -3 food", blocks.get(1).lines().get(0),
                "no -0 PP token when prestige loss is zero");
    }

    @Test
    void nextRoundAckPendingMarksLocalAckWhenRemoved() {
        ClientLobbyModel lobbyModel = new ClientLobbyModel("alice");
        ClientMatchModel gameModel = new ClientMatchModel("alice");
        CapturingView view = new CapturingView();
        ClientLobbyEventApplier lobbyAdapter =
                new ClientLobbyEventApplier(lobbyModel, new ClientMatchModel("alice"), view);
        ClientMatchEventApplier gameAdapter = new ClientMatchEventApplier(gameModel, view);
        ClientEventRouter dispatcher = new ClientEventRouter(gameAdapter, lobbyAdapter);

        dispatcher.dispatchEvent(new NetworkResponse("NEXT_ROUND_ACK_PENDING", null, null,
                Map.of("pending", List.of("alice", "bob"))));
        assertFalse(gameModel.isMyAckSent(), "alice still pending → ack not sent");
        assertEquals(List.of("alice", "bob"), gameModel.getPendingNextRoundAcks());

        dispatcher.dispatchEvent(new NetworkResponse("NEXT_ROUND_ACK_PENDING", null, null,
                Map.of("pending", List.of("bob"))));
        assertTrue(gameModel.isMyAckSent(), "alice removed from pending → ack inferred");
        assertEquals(List.of("bob"), gameModel.getPendingNextRoundAcks());
    }

    private static final class CapturingView implements ClientView {
        private final ArrayList<String> errors = new ArrayList<>();

        @Override
        public void renderLobby(ClientLobbyModel lobbyModel) {
        }

        @Override
        public void renderGame(ClientMatchModel gameModel) {
        }

        @Override
        public void onError(String message) {
            errors.add(message);
        }

        @Override
        public void onInfo(String message) {
        }
    }
}
