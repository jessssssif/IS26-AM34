package it.polimi.ingsw.scenario;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.lobby.LobbyServiceImpl;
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

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Scenario verifying that two independent game rooms managed by the same
 * {@link ServerRoomDirectory}, {@link ServerConnectionRegistry} and
 * {@link LobbyServiceImpl} instances are fully isolated from one another.
 *
 * <p>This is the multi-room counterpart to
 * {@link DisconnectReconnectScenarioTest}: the wiring is identical (real
 * {@link LobbyServiceImpl} driving real {@link GameStateController}s, with
 * one {@link RecordingClientEventSink} per player standing in for a network
 * connection), but here TWO rooms are created side by side — "alice"/"bob"
 * in room 1, "carol"/"dave" in room 2 — to prove that:
 * <ul>
 *     <li>events broadcast inside one room never reach the other room's
 *     sinks ({@link NetworkEvent#roomId()} never leaks across rooms);</li>
 *     <li>{@link ServerRoomDirectory#getControllerForPlayer(String)}
 *     resolves each player to THEIR room's {@link GameStateController},
 *     never the other room's;</li>
 *     <li>driving a concrete action in one room produces no observable
 *     effect (no new events at all) in the other room's sinks.</li>
 * </ul>
 *
 * <p>Setup mirrors {@code DisconnectReconnectScenarioTest}'s
 * {@code @BeforeEach}: both rooms are created, joined, marked ready and
 * started, then both pairs of players choose colours. For a 2-player game
 * the second {@code handleColorChoice} call immediately triggers
 * {@code placeTotemRandomly()}, so by the end of setup both rooms have
 * progressed into the placement round and their sinks already contain the
 * full chain of setup events (PREPARATION_COMPLETE, COLOR_ASSIGNED,
 * GAME_STARTED, PLACE_YOUR_TOTEM, ...).
 */
class MultiRoomConcurrencyScenarioTest {

    private ServerRoomDirectory directory;
    private ServerConnectionRegistry registry;
    private LobbyView lobbyView;
    private LobbyServiceImpl lobbyService;

    private RoomId roomId1;
    private RoomId roomId2;

    private RecordingClientEventSink aliceSink;
    private RecordingClientEventSink bobSink;
    private RecordingClientEventSink carolSink;
    private RecordingClientEventSink daveSink;

    private GameStateController ctrl1;
    private GameStateController ctrl2;

    @BeforeEach
    void setUp() {
        directory = new ServerRoomDirectory();
        registry = new ServerConnectionRegistry();
        lobbyView = mock(LobbyView.class);
        lobbyService = new LobbyServiceImpl(directory, lobbyView, registry);

        // Room 1: alice + bob
        roomId1 = lobbyService.createRoom(new CreateRoomRequest("alice", 2));
        lobbyService.joinRoom(new JoinRoomRequest("bob", roomId1));

        // Room 2: carol + dave
        roomId2 = lobbyService.createRoom(new CreateRoomRequest("carol", 2));
        lobbyService.joinRoom(new JoinRoomRequest("dave", roomId2));

        // One sink per player, each bound to ITS room.
        aliceSink = new RecordingClientEventSink();
        ConnectionId aliceConn = new ConnectionId("alice-conn");
        registry.register(aliceConn, "alice", aliceSink, TransportType.TCP);
        registry.bindRoom(aliceConn, roomId1);

        bobSink = new RecordingClientEventSink();
        ConnectionId bobConn = new ConnectionId("bob-conn");
        registry.register(bobConn, "bob", bobSink, TransportType.TCP);
        registry.bindRoom(bobConn, roomId1);

        carolSink = new RecordingClientEventSink();
        ConnectionId carolConn = new ConnectionId("carol-conn");
        registry.register(carolConn, "carol", carolSink, TransportType.TCP);
        registry.bindRoom(carolConn, roomId2);

        daveSink = new RecordingClientEventSink();
        ConnectionId daveConn = new ConnectionId("dave-conn");
        registry.register(daveConn, "dave", daveSink, TransportType.TCP);
        registry.bindRoom(daveConn, roomId2);

        // Start both rooms.
        lobbyService.markReady("alice", roomId1, true);
        lobbyService.markReady("bob", roomId1, true);
        lobbyService.startRoom("alice", roomId1);

        lobbyService.markReady("carol", roomId2, true);
        lobbyService.markReady("dave", roomId2, true);
        lobbyService.startRoom("carol", roomId2);

        ctrl1 = directory.getController(roomId1).orElseThrow();
        ctrl2 = directory.getController(roomId2).orElseThrow();

        // Both rooms past colour-choice: for a 2-player game the second
        // handleColorChoice immediately triggers placeTotemRandomly(), so
        // PLACE_YOUR_TOTEM (and the rest of the setup chatter) is already
        // in each room's sinks by the time setUp() returns.
        ctrl1.handleColorChoice("alice", Color.RED);
        ctrl1.handleColorChoice("bob", Color.BLUE);
        ctrl2.handleColorChoice("carol", Color.BLACK);
        ctrl2.handleColorChoice("dave", Color.WHITE);
    }

    @Test
    @DisplayName("Events broadcast in room 1 never reach room 2's sinks, and vice versa")
    void eventsFromOneRoomNeverReachTheOtherRoomsSinks() {
        for (NetworkEvent event : aliceSink.events()) {
            assertEquals(roomId1, event.roomId(),
                    () -> "leaked event into alice's sink from another room: " + event);
        }
        for (NetworkEvent event : bobSink.events()) {
            assertEquals(roomId1, event.roomId(),
                    () -> "leaked event into bob's sink from another room: " + event);
        }
        for (NetworkEvent event : carolSink.events()) {
            assertEquals(roomId2, event.roomId(),
                    () -> "leaked event into carol's sink from another room: " + event);
        }
        for (NetworkEvent event : daveSink.events()) {
            assertEquals(roomId2, event.roomId(),
                    () -> "leaked event into dave's sink from another room: " + event);
        }

        // Sanity check: both rooms must actually have produced events for
        // the assertions above to be meaningful (an empty sink trivially
        // satisfies allMatch/equals checks).
        assertFalse(aliceSink.events().isEmpty(), "alice's sink must have received setup events");
        assertFalse(carolSink.events().isEmpty(), "carol's sink must have received setup events");

        assertTrue(aliceSink.events().stream().allMatch(e -> e.roomId().equals(roomId1)),
                () -> "room2's id (" + roomId2 + ") must never appear in alice's sink");
        assertTrue(bobSink.events().stream().allMatch(e -> e.roomId().equals(roomId1)),
                () -> "room2's id (" + roomId2 + ") must never appear in bob's sink");
        assertTrue(carolSink.events().stream().allMatch(e -> e.roomId().equals(roomId2)),
                () -> "room1's id (" + roomId1 + ") must never appear in carol's sink");
        assertTrue(daveSink.events().stream().allMatch(e -> e.roomId().equals(roomId2)),
                () -> "room1's id (" + roomId1 + ") must never appear in dave's sink");
    }

    @Test
    @DisplayName("getControllerForPlayer resolves each player to their own room's controller")
    void getControllerForPlayerResolvesToTheCorrectRoomsController() {
        Optional<GameStateController> aliceCtrl = directory.getControllerForPlayer("alice");
        Optional<GameStateController> bobCtrl = directory.getControllerForPlayer("bob");
        Optional<GameStateController> carolCtrl = directory.getControllerForPlayer("carol");
        Optional<GameStateController> daveCtrl = directory.getControllerForPlayer("dave");

        assertTrue(aliceCtrl.isPresent(), "alice must resolve to a controller");
        assertTrue(bobCtrl.isPresent(), "bob must resolve to a controller");
        assertTrue(carolCtrl.isPresent(), "carol must resolve to a controller");
        assertTrue(daveCtrl.isPresent(), "dave must resolve to a controller");

        assertSame(ctrl1, aliceCtrl.get(), "alice must resolve to room 1's controller");
        assertSame(ctrl1, bobCtrl.get(), "bob must resolve to room 1's controller");
        assertSame(ctrl2, carolCtrl.get(), "carol must resolve to room 2's controller");
        assertSame(ctrl2, daveCtrl.get(), "dave must resolve to room 2's controller");

        assertNotSame(ctrl1, ctrl2, "the two rooms must have distinct controllers");
    }

    @Test
    @DisplayName("Driving a totem placement in room 1 produces no events in room 2's sinks")
    void actionInOneRoomDoesNotProduceEventsInTheOtherRoom() {
        // placeTotemRandomly() shuffled turn order independently in each
        // room; determine which of alice/bob room1 prompted first from the
        // PLACE_YOUR_TOTEM broadcast already recorded by setUp() (pattern
        // from DisconnectReconnectScenarioTest), BEFORE discarding it below.
        NetworkEvent placePrompt = aliceSink.allOf("PLACE_YOUR_TOTEM").get(0);
        String firstPlacer = placePrompt.recipientNickname();

        // Discard setup chatter so subsequent assertions only see events
        // produced by the placement driven below.
        aliceSink.reset();
        bobSink.reset();
        carolSink.reset();
        daveSink.reset();

        ctrl1.handleTotemPlacement(firstPlacer, new OfferCard(null, 0, 0, 0, 0));

        // Room 2 must observe absolutely nothing from room 1's placement.
        assertTrue(carolSink.events().isEmpty(),
                () -> "room2 (carol) must not see any event from room1's action, got: " + carolSink.events());
        assertTrue(daveSink.events().isEmpty(),
                () -> "room2 (dave) must not see any event from room1's action, got: " + daveSink.events());

        // Room 1 must have actually observed the placement take effect.
        assertTrue(aliceSink.has("TOTEM_PLACED") || bobSink.has("TOTEM_PLACED"),
                "room1 must observe TOTEM_PLACED after " + firstPlacer + "'s placement");
    }
}
