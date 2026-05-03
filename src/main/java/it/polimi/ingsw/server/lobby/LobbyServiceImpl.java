package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.server.db.GameResultRepository;
import it.polimi.ingsw.server.db.NoOpGameResultRepository;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.shared.lobby.*;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Lobby service: handles room lifecycle and launches the game when a room is
 * started by the host.
 * When {@link #startRoom} is called successfully, this class:
 * <ol>
 *   <li>Marks the room as in-game and notifies clients.</li>
 *   <li>Builds the initial game state (Dashboard + Players) via
 *       {@link PreparationController}.</li>
 *   <li>Creates a {@link GameStateController} wired to a
 *       {@link NetworkEventHandlerAdapter} so game events reach clients over
 *       the network.</li>
 *   <li>Stores the controller in {@link ServerRoomDirectory} so that
 *       {@link it.polimi.ingsw.server.bootstrap.RoomRoutingControllerApi}
 *       can route subsequent in-game requests to it.</li>
 * </ol>
 */
public class LobbyServiceImpl implements LobbyService {

    private static final int MIN_PLAYERS_TO_START = 2;
    private static final int MIN_TARGET_PLAYERS   = 2;
    private static final int MAX_TARGET_PLAYERS   = 5;

    private final ServerRoomDirectory      roomDirectory;
    private final LobbyView                lobbyView;
    private final ServerConnectionRegistry connectionRegistry;
    private final GameResultRepository     resultRepository;

    /** Backward-compatible constructor — no DB. */
    public LobbyServiceImpl(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry
    ) {
        this(roomDirectory, lobbyView, connectionRegistry, new NoOpGameResultRepository());
    }

    public LobbyServiceImpl(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry,
            GameResultRepository resultRepository
    ) {
        this.roomDirectory      = Objects.requireNonNull(roomDirectory,      "roomDirectory cannot be null");
        this.lobbyView          = Objects.requireNonNull(lobbyView,          "lobbyView cannot be null");
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry, "connectionRegistry cannot be null");
        this.resultRepository   = Objects.requireNonNull(resultRepository,   "resultRepository cannot be null");
    }

    // ── LobbyService ───────────────────────────────────────────────────────

    @Override
    public RoomId createRoom(CreateRoomRequest request) {
        Objects.requireNonNull(request, "request cannot be null");
        validateTargetPlayers(request.targetPlayers());
        GameRoomContext room = roomDirectory.openRoom(
                request.ownerNickname(), request.targetPlayers(), MIN_PLAYERS_TO_START);
        lobbyView.notifyRoomCreated(room.toSummaryView());

        // DEBUG
        System.out.println(("[LobbyServiceImpl] Room created : " + room.getRoomId().value() + "( owner " +  request.ownerNickname() + " ) " + " targetPlayers = " + request.targetPlayers() + ")"));


        return room.getRoomId();
    }

    @Override
    public void joinRoom(JoinRoomRequest request) {
        Objects.requireNonNull(request, "request cannot be null");
        GameRoomContext room = findRoomOrNotify(request.roomId(), request.nickname());
        if (room == null) return;
        try {
            room.attachPlayer(request.nickname());
            lobbyView.notifyRoomJoined(request.nickname(), request.roomId());
            lobbyView.notifyRoomUpdated(room.toSummaryView());
        } catch (IllegalArgumentException | IllegalStateException ex) {
            lobbyView.notifyLobbyError(request.nickname(), ex.getMessage());
        }
    }

    @Override
    public void leaveRoom(String nickname, RoomId roomId) {
        GameRoomContext room = findRoomOrNotify(roomId, nickname);
        if (room == null) return;
        if (!room.getPlayers().contains(nickname)) {
            lobbyView.notifyLobbyError(nickname, "Player is not in room " + roomId.value());
            return;
        }
        room.detachPlayer(nickname);
        lobbyView.notifyRoomLeft(nickname, roomId);
        if (room.getPlayers().isEmpty() || !room.isOpen()) {
            roomDirectory.closeRoom(roomId);
            lobbyView.notifyRoomClosed(roomId);
            return;
        }
        lobbyView.notifyRoomUpdated(room.toSummaryView());
    }

    @Override
    public void markReady(String nickname, RoomId roomId, boolean ready) {
        GameRoomContext room = findRoomOrNotify(roomId, nickname);
        if (room == null) return;
        try {
            room.setPlayerReady(nickname, ready);
            lobbyView.notifyRoomReadyChanged(nickname, roomId, ready);
            lobbyView.notifyRoomUpdated(room.toSummaryView());
        } catch (IllegalArgumentException ex) {
            lobbyView.notifyLobbyError(nickname, ex.getMessage());
        }
    }

    @Override
    public void startRoom(String nickname, RoomId roomId) {
        GameRoomContext room = findRoomOrNotify(roomId, nickname);
        if (room == null) return;
        if (!room.getOwnerNickname().equals(nickname)) {
            lobbyView.notifyLobbyError(nickname, "Only the host can start the room.");
            return;
        }
        if (!room.canHostStartNow()) {
            lobbyView.notifyLobbyError(nickname, "Not enough ready players to start.");
            return;
        }

        room.setInGame();
        lobbyView.notifyRoomStarted(roomId);
        lobbyView.notifyRoomUpdated(room.toSummaryView());

        launchGame(room);
    }

    @Override
    public List<RoomSummaryView> listOpenRooms() {
        return roomDirectory.getOpenRooms().stream()
                .map(GameRoomContext::toSummaryView)
                .toList();
    }

    // ── Game initialisation ────────────────────────────────────────────────

    /**
     * Builds the game state and creates the {@link GameStateController} for
     * the given room.* Player objects are created with the real nicknames from the room so that
     * {@link GameStateController#handleColorChoice} can match incoming requests
     * by nickname without any additional lookup.
     */
    private void launchGame(GameRoomContext room) {
        RoomId roomId      = room.getRoomId();
        List<String> nicks = room.getPlayers();

        try {
            // Wire the EventHandler to the network so setup and game events reach clients.
            ServerVirtualView virtualView = new ServerVirtualView(connectionRegistry, roomId);
            NetworkEventHandlerAdapter eventHandler =
                    new NetworkEventHandlerAdapter(virtualView, roomId);

            // Build dashboard and deck using PreparationController.
            PreparationController prep = new PreparationController(nicks.size(), nicks, eventHandler);
            PreparationController.GameSetup setup = prep.prepare();
            List<Player> players = new ArrayList<>(setup.players);

            // Create, wire and store the controller.
            GameStateController ctrl =
                    new GameStateController(players, setup.dashboard, eventHandler, resultRepository);
            roomDirectory.storeController(roomId, ctrl);

            System.out.println("[LobbyServiceImpl] Game launched for room " + roomId.value()
                    + " with " + nicks.size() + " players.");

        } catch (Exception ex) {
            System.err.println("[LobbyServiceImpl] Failed to launch game for room "
                    + roomId.value() + ": " + ex.getMessage());
            lobbyView.notifyLobbyError(null, "Game launch failed: " + ex.getMessage());
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private static void validateTargetPlayers(int n) {
        if (n < MIN_TARGET_PLAYERS || n > MAX_TARGET_PLAYERS)
            throw new IllegalArgumentException(
                    "targetPlayers must be in [" + MIN_TARGET_PLAYERS
                            + ", " + MAX_TARGET_PLAYERS + "]");
    }

    private GameRoomContext findRoomOrNotify(RoomId roomId, String recipientNickname) {
        Objects.requireNonNull(roomId, "roomId cannot be null");
        GameRoomContext room = roomDirectory.getRoom(roomId).orElse(null);
        if (room == null)
            lobbyView.notifyLobbyError(recipientNickname, "Room not found: " + roomId.value());
        return room;
    }
}
