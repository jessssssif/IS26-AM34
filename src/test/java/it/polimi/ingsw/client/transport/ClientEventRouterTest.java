package it.polimi.ingsw.client.transport;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.lobby.ClientLobbyEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.view.ClientView;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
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

        dispatcher.dispatchEvent(new NetworkEvent(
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

        dispatcher.dispatchEvent(new NetworkEvent(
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

        dispatcher.dispatchEvent(new NetworkEvent(
                "GAME_STARTED",
                null,
                new RoomId("room-1"),
                Map.of("turnOrder", List.of(
                        Map.of("position", 1, "nickname", "alice", "color", "RED", "food", 3),
                        Map.of("position", 2, "nickname", "bob", "color", "BLUE", "food", 3)
                ))
        ));
        assertEquals(2, gameModel.getTurnOrder().size());

        dispatcher.dispatchEvent(new NetworkEvent(
                "CARD_PICKED",
                "alice",
                new RoomId("room-1"),
                Map.of("card", "HUNTER", "food", 4, "prestige", 1)
        ));
        assertEquals(4, gameModel.getFood());
        assertEquals(1, gameModel.getPrestige());

        dispatcher.dispatchEvent(new NetworkEvent(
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

        dispatcher.dispatchEvent(new NetworkEvent("ROOM_JOINED", "alice", null, Map.of()));

        assertFalse(view.errors.isEmpty());
        assertTrue(view.errors.get(0).contains("Malformed event"));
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
