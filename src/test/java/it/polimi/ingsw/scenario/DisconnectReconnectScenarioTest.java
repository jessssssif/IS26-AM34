package it.polimi.ingsw.scenario;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.lobby.LobbyServiceImpl;
import it.polimi.ingsw.server.network.ConnectionLifecycleHandler;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.JoinRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.testutil.RecordingClientEventSink;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * End-to-end scenario for the "resilience to disconnections" feature (FA4),
 * exercised through the REAL production wiring: {@link ServerConnectionRegistry},
 * {@link ServerRoomDirectory}, {@link LobbyServiceImpl} and
 * {@link ConnectionLifecycleHandler} all run as real collaborators — the only
 * mock is {@link LobbyView}, a thin notification interface.
 *
 * <p>This is deliberately a HIGHER layer than
 * {@code it.polimi.ingsw.game.controller.phases.RoundControllerDisconnectTest},
 * which calls {@link GameStateController#markDisconnected} /
 * {@link GameStateController#markReconnected} directly on a hand-built
 * {@code RoundController} with no network registry or lobby service involved.
 * Here the disconnect/reconnect is driven from the network edge
 * ({@link ConnectionLifecycleHandler#onConnectionLost} and
 * {@link it.polimi.ingsw.server.lobby.LobbyService#reconnect}), verifying that
 * the broadcasts ({@code PLAYER_DISCONNECTED}, {@code MATCH_SUSPENDED},
 * {@code PLAYER_RECONNECTED}, {@code MATCH_RESUMED}, {@code GAME_STATE_SNAPSHOT})
 * actually reach the right {@link RecordingClientEventSink}s, and that the round
 * controller keeps working afterwards.
 *
 * <p>Setup: a 2-player room ("alice", "bob") is created, joined, marked ready
 * and started via {@link LobbyServiceImpl}, with one
 * {@link RecordingClientEventSink} registered per player so
 * {@code ServerMatchEventBroadcaster} can route events to each "connection".
 * Both players choose a color, which (for a 2-player game) immediately moves
 * the match past color-choice into the placement round — this matters because
 * the reconnect snapshot's {@code interactionState} must reflect a round-phase
 * state ({@code PLACE_TOTEM} / {@code WAITING}), not the initial color prompt.
 */
class DisconnectReconnectScenarioTest {

    private ServerRoomDirectory directory;
    private ServerConnectionRegistry registry;
    private LobbyView lobbyView;
    private LobbyServiceImpl lobbyService;
    private ConnectionLifecycleHandler handler;
    private RoomId roomId;

    private RecordingClientEventSink aliceSink;
    private RecordingClientEventSink bobSink;
    private ConnectionId aliceConn;
    private ConnectionId bobConn;

    /** Nickname of whichever player placeTotemRandomly() prompted first
     *  (turn order is shuffled, so this is determined empirically). */
    private String firstPlacer;
    private String secondPlacer;

    @BeforeEach
    void setUp() {
        directory = new ServerRoomDirectory();
        registry = new ServerConnectionRegistry();
        lobbyView = mock(LobbyView.class);
        lobbyService = new LobbyServiceImpl(directory, lobbyView, registry);
        handler = new ConnectionLifecycleHandler(registry, directory, lobbyService);
        lobbyService.setLifecycleHandler(handler);
        handler.setLobbyView(lobbyView);

        roomId = lobbyService.createRoom(new CreateRoomRequest("alice", 2));
        lobbyService.joinRoom(new JoinRoomRequest("bob", roomId));

        aliceSink = new RecordingClientEventSink();
        aliceConn = new ConnectionId("alice-conn-1");
        registry.register(aliceConn, "alice", aliceSink, TransportType.TCP);
        registry.bindRoom(aliceConn, roomId);

        bobSink = new RecordingClientEventSink();
        bobConn = new ConnectionId("bob-conn-1");
        registry.register(bobConn, "bob", bobSink, TransportType.TCP);
        registry.bindRoom(bobConn, roomId);

        lobbyService.markReady("alice", roomId, true);
        lobbyService.markReady("bob", roomId, true);
        lobbyService.startRoom("alice", roomId);

        // Past color-choice: both players pick a color. For a 2-player game
        // this triggers placeTotemRandomly(), moving the match into the
        // placement round so the reconnect snapshot reflects round-phase
        // state rather than the initial COLOR_ASSIGNED prompts.
        GameStateController ctrl = directory.getController(roomId).orElseThrow();
        ctrl.handleColorChoice("alice", Color.RED);
        ctrl.handleColorChoice("bob", Color.BLUE);

        // placeTotemRandomly() shuffles turn order, so determine empirically
        // which player was prompted first (PLACE_YOUR_TOTEM, scope=ROOM —
        // both sinks saw it) before discarding the setup chatter.
        NetworkEvent placePrompt = aliceSink.allOf("PLACE_YOUR_TOTEM").get(0);
        firstPlacer = placePrompt.recipientNickname();
        secondPlacer = "alice".equals(firstPlacer) ? "bob" : "alice";

        // Discard setup chatter (PREPARATION_COMPLETE, COLOR_ASSIGNED,
        // COLOR_TAKEN, GAME_STARTED, OFFER_TILES_AVAILABLE,
        // BOARD_ROWS_UPDATED, PLACE_YOUR_TOTEM, ...) so later assertions only
        // see events from the disconnect/reconnect point onward.
        aliceSink.reset();
        bobSink.reset();
    }

    /** Returns the real {@link GameStateController} stored for {@link #roomId}. */
    private GameStateController controller() {
        return directory.getController(roomId).orElseThrow();
    }

    @Test
    @DisplayName("Disconnecting the waiting player during the placement round broadcasts PLAYER_DISCONNECTED and MATCH_SUSPENDED to the whole room")
    void disconnectDuringPlacementRoundBroadcastsToRoom() {
        // In a 2-player room, disconnecting either player drops activeCount
        // to 1, so the suspend/resume machinery fires the same way regardless
        // of whether the disconnector is the currently-prompted actor. We
        // deliberately disconnect "bob" here and document this choice; the
        // reconnect test below additionally drives the game forward
        // afterwards to confirm the round controller is unaffected.
        handler.onConnectionLost(bobConn);

        assertTrue(aliceSink.has("PLAYER_DISCONNECTED"),
                "The remaining player must be told that bob disconnected.");
        assertTrue(bobSink.has("PLAYER_DISCONNECTED"),
                "sendToRoom is called before the dying connection is unregistered, "
                        + "so bob's own (still-registered) sink also receives PLAYER_DISCONNECTED.");

        NetworkEvent disconnected = aliceSink.allOf("PLAYER_DISCONNECTED").get(0);
        assertEquals("bob", disconnected.payload().get("nickname"),
                "PLAYER_DISCONNECTED payload must name the disconnecting player.");

        assertTrue(aliceSink.has("MATCH_SUSPENDED"),
                "With only one player left connected (activeCount == 1), the match must suspend.");
        assertTrue(bobSink.has("MATCH_SUSPENDED"),
                "MATCH_SUSPENDED is also broadcast to bob's still-registered sink.");

        assertTrue(controller() != null, "Controller must remain available while suspended.");
    }

    @Test
    @DisplayName("Reconnecting after a disconnect resumes the match, broadcasts PLAYER_RECONNECTED and MATCH_RESUMED, and sends a snapshot only to the rejoining player")
    void reconnectAfterDisconnectResumesMatchAndSendsSnapshotOnlyToRejoiningPlayer() {
        // 1. bob disconnects: match suspends (2-player room → activeCount == 1).
        handler.onConnectionLost(bobConn);
        assertTrue(aliceSink.has("MATCH_SUSPENDED"), "Match must be suspended after bob's disconnect.");

        // 2. Simulate the real transport order: onConnectionLost runs BEFORE
        // the registry entry is removed. Unregistering now creates the
        // "zombie room" record that reconnect() looks up.
        registry.unregister(bobConn);
        assertEquals(roomId, registry.getZombieRoomFor("bob").orElse(null),
                "Unregistering the dropped connection must leave a zombie-room record for bob.");

        // Reset sinks so subsequent assertions only see reconnect-time events.
        aliceSink.reset();
        bobSink.reset();

        // 3. bob reconnects on a brand-new ConnectionId (not yet bound to a room
        // — lobbyService.reconnect performs the binding).
        RecordingClientEventSink bobNewSink = new RecordingClientEventSink();
        ConnectionId bobConn2 = new ConnectionId("bob-conn-2");
        registry.register(bobConn2, "bob", bobNewSink, TransportType.TCP);

        boolean reconnected = lobbyService.reconnect("bob", roomId);
        assertTrue(reconnected, "reconnect() must succeed when a zombie room matches the requested roomId.");

        // 4. PLAYER_RECONNECTED must reach everyone in the room (alice's
        // still-bound sink and bob's freshly-bound sink).
        assertTrue(aliceSink.has("PLAYER_RECONNECTED"),
                "alice must be told that bob reconnected.");
        assertTrue(bobNewSink.has("PLAYER_RECONNECTED"),
                "bob's new sink (now bound to the room) must also see PLAYER_RECONNECTED.");
        NetworkEvent reconnectedEvent = aliceSink.allOf("PLAYER_RECONNECTED").get(0);
        assertEquals("bob", reconnectedEvent.payload().get("nickname"));

        // 5. A suspend timer was pending (from step 1), so reconnect must
        // cancel it and broadcast MATCH_RESUMED to the room.
        assertTrue(aliceSink.has("MATCH_RESUMED"),
                "Cancelling a pending suspend timer on reconnect must broadcast MATCH_RESUMED.");
        assertTrue(bobNewSink.has("MATCH_RESUMED"),
                "bob's new sink must also observe MATCH_RESUMED.");

        // 6. The reconnect snapshot is targeted (no scope=ROOM): exactly one
        // GAME_STATE_SNAPSHOT must reach bob's new sink, and alice's sink must
        // not receive a second one.
        assertEquals(1, bobNewSink.count("GAME_STATE_SNAPSHOT"),
                "The reconnecting player's new sink must receive exactly one GAME_STATE_SNAPSHOT.");
        assertFalse(aliceSink.has("GAME_STATE_SNAPSHOT"),
                "The other player must NOT receive a GAME_STATE_SNAPSHOT meant for the reconnecting player.");

        NetworkEvent snapshot = bobNewSink.allOf("GAME_STATE_SNAPSHOT").get(0);
        Map<String, Object> payload = snapshot.payload();

        // 7. The snapshot must reflect a resumed, round-phase state: suspended
        // must be false (match was resumed) and interactionState must be one
        // of the round-phase states, not the initial color-choice prompt.
        assertEquals(false, payload.get("suspended"),
                "After a successful reconnect the match must no longer be suspended.");
        Object interactionState = payload.get("interactionState");
        assertTrue(
                "PLACE_TOTEM".equals(interactionState)
                        || "TURN_ACTION".equals(interactionState)
                        || "WAITING".equals(interactionState),
                "interactionState must be a round-phase state after reconnecting mid-placement, was: " + interactionState);

        // Sanity-check a handful of expected snapshot keys are present.
        assertTrue(payload.containsKey("players"));
        assertTrue(payload.containsKey("upperRow"));
        assertTrue(payload.containsKey("lowerRow"));
        assertTrue(payload.containsKey("turnOrder"));
        assertTrue(payload.containsKey("offerTiles"));
        assertTrue(payload.containsKey("currentEraName"));
        assertTrue(payload.containsKey("currentRound"));
        assertTrue(payload.containsKey("currentActor"));
        assertTrue(payload.containsKey("gameEnded"));
        assertTrue(payload.containsKey("pendingNextRoundAcks"));
    }

    @Test
    @DisplayName("After a disconnect/reconnect cycle the round controller keeps processing the placement round without errors")
    void gameContinuesNormallyAfterReconnectCycle() {
        // 1. bob disconnects -> match suspends (2-player room, activeCount == 1).
        handler.onConnectionLost(bobConn);
        registry.unregister(bobConn);

        // 2. bob reconnects on a new connection -> match resumes.
        RecordingClientEventSink bobNewSink = new RecordingClientEventSink();
        ConnectionId bobConn2 = new ConnectionId("bob-conn-2");
        registry.register(bobConn2, "bob", bobNewSink, TransportType.TCP);
        assertTrue(lobbyService.reconnect("bob", roomId), "Reconnect must succeed.");

        aliceSink.reset();
        bobNewSink.reset();
        bobSink.reset();

        // 3. Drive the current actor's pending placement on offer tile A
        // (letterOrder 0). resolveOfferCard() matches purely by letterOrder,
        // so a stub OfferCard is sufficient — mirroring how the TCP handler
        // resolves placements sent by clients.
        GameStateController ctrl = controller();
        ctrl.handleTotemPlacement(firstPlacer, new OfferCard(null, 0, 0, 0, 0));

        // No ERROR event should have been sent to either player: the round
        // controller must still be in a valid state after the suspend/resume
        // cycle and accept the pending player's action.
        assertFalse(aliceSink.has("ERROR"),
                "No ERROR should be sent to alice after the suspend/resume cycle.");
        assertFalse(bobSink.has("ERROR") || bobNewSink.has("ERROR"),
                "No ERROR should be sent to bob after the suspend/resume cycle.");

        // The placement must have produced normal game-flow events: either
        // TOTEM_PLACED (model listener) plus a PLACE_YOUR_TOTEM prompt for
        // the second player, or ALL_TOTEMS_PLACED if that was the last one.
        assertTrue(aliceSink.has("TOTEM_PLACED") || bobNewSink.has("TOTEM_PLACED") || bobSink.has("TOTEM_PLACED"),
                "TOTEM_PLACED must be broadcast after " + firstPlacer + " places their totem.");
        assertTrue(aliceSink.has("PLACE_YOUR_TOTEM") || bobNewSink.has("PLACE_YOUR_TOTEM")
                        || bobSink.has("PLACE_YOUR_TOTEM") || aliceSink.has("ALL_TOTEMS_PLACED")
                        || bobNewSink.has("ALL_TOTEMS_PLACED") || bobSink.has("ALL_TOTEMS_PLACED"),
                "After " + firstPlacer + "'s placement, " + secondPlacer
                        + " must be prompted to place (or placement phase must be complete).");

        // 4. The second player's placement must also be accepted cleanly.
        ctrl.handleTotemPlacement(secondPlacer, new OfferCard(null, 0, 1, 0, 0));
        assertFalse(aliceSink.has("ERROR"), "No ERROR for alice after " + secondPlacer + "'s placement.");
        assertFalse(bobSink.has("ERROR") || bobNewSink.has("ERROR"),
                "No ERROR for bob after " + secondPlacer + "'s placement.");
    }
}
