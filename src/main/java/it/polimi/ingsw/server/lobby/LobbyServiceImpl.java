package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.server.db.GameResultRepository;
import it.polimi.ingsw.server.db.NoOpGameResultRepository;
import it.polimi.ingsw.server.match.GameEventBroadcaster;
import it.polimi.ingsw.server.match.MatchEventBroadcaster;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.shared.lobby.*;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.game.utility.ConfigLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Lobby service: handles room lifecycle and launches the game when a room is
 * started by the host.
 * When {@link #startRoom} is called successfully, this class:
 * <ol>
 *   <li>Marks the room as in-game and notifies clients.</li>
 *   <li>Builds the initial game state (Dashboard + Players) via
 *       {@link PreparationController}.</li>
 *   <li>Creates a {@link GameStateController} wired to a
 *       {@link GameEventBroadcaster} so game events reach clients over
 *       the network.</li>
 *   <li>Stores the controller in {@link ServerRoomDirectory} so that
 *       {@link it.polimi.ingsw.server.match.RoomScopedServerController}
 *       can route subsequent in-game requests to it.</li>
 * </ol>
 */
public class LobbyServiceImpl implements LobbyService {

    private static final int MIN_PLAYERS_TO_START = ConfigLoader.getInt("room.players.min", 2);
    private static final int MIN_TARGET_PLAYERS = ConfigLoader.getInt("room.players.min", 2);
    private static final int MAX_TARGET_PLAYERS = ConfigLoader.getInt("room.players.max", 5);

    private final ServerRoomDirectory roomDirectory;
    private final LobbyView lobbyView;
    private final ServerConnectionRegistry connectionRegistry;
    private final GameResultRepository resultRepository;

    /** Convenience constructor for setups without a persistent database. */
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
        this.roomDirectory = Objects.requireNonNull(roomDirectory, "roomDirectory cannot be null");
        this.lobbyView = Objects.requireNonNull(lobbyView, "lobbyView cannot be null");
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry, "connectionRegistry cannot be null");
        this.resultRepository = Objects.requireNonNull(resultRepository, "resultRepository cannot be null");
    }

    // ── LobbyService ───────────────────────────────────────────────────────

    @Override
    public RoomId createRoom(CreateRoomRequest request) {
        Objects.requireNonNull(request, "request cannot be null");
        validateTargetPlayers(request.targetPlayers());

        // Uniqueness rules: the only restriction is "no two players with the
        // same nickname inside the same room", enforced by
        // GameRoomContext.attachPlayer when joining. The owner is allowed to
        // open multiple rooms and the same nickname may appear in different
        // rooms simultaneously (e.g. two devices with the same display name).
        GameRoomContext room = roomDirectory.openRoom(
                request.ownerNickname(), request.targetPlayers(), MIN_PLAYERS_TO_START);
        lobbyView.notifyRoomCreated(room.toSummaryView());

        System.out.println("[LobbyServiceImpl] Room created: " + room.getRoomId().value()
                + " (owner " + request.ownerNickname()
                + ", targetPlayers=" + request.targetPlayers() + ")");

        return room.getRoomId();
    }

    @Override
    public boolean joinRoom(JoinRoomRequest request) {
        Objects.requireNonNull(request, "request cannot be null");

        // Canonicalise the nickname once: the rest of the system (registry,
        // GameRoomContext, broadcasters) all key on the lower-cased form.
        // Without this, lobbyView notifications would surface the
        // unnormalised "Alice" while attachPlayer/getSinkInRoom etc. work
        // on "alice", leading to mismatch when subscribers compare nicks.
        String nickname = IdentityNormalizer.normalizeNickname(request.nickname());

        // No cross-room check: the same nickname is allowed across different
        // rooms — a player joining "room-1" and then also "room-2" is
        // legitimate. Intra-room duplicates are rejected by
        // GameRoomContext.attachPlayer below.
        GameRoomContext room = findRoomOrNotify(request.roomId(), nickname);
        if (room == null) return false;
        try {
            room.attachPlayer(nickname);
            lobbyView.notifyRoomJoined(nickname, request.roomId());
            lobbyView.notifyRoomUpdated(room.toSummaryView());
            return true;
        } catch (IllegalArgumentException | IllegalStateException ex) {
            lobbyView.notifyLobbyError(nickname, ex.getMessage());
            return false;
        }
    }

    @Override
    public boolean leaveRoom(String nickname, RoomId roomId) {
        String normalised = IdentityNormalizer.normalizeNickname(nickname);
        GameRoomContext room = findRoomOrNotify(roomId, normalised);
        if (room == null) return false;
        if (!room.getPlayers().contains(normalised)) {
            lobbyView.notifyLobbyError(normalised, "Player is not in room " + roomId.value());
            return false;
        }

        // In-game leave: the model can't continue with a missing player, so
        // we tear the match down for everyone still in the room (including
        // any zombie sessions of disconnected players).
        Optional<GameStateController> controller = roomDirectory.getController(roomId);
        if (controller.isPresent()) {
            controller.get().terminateMatch("Player " + normalised + " left the match.");
            for (String player : room.getPlayers()) {
                connectionRegistry.clearZombieRoom(IdentityNormalizer.normalizeNickname(player));
            }
            roomDirectory.closeRoom(roomId);
            lobbyView.notifyRoomLeft(normalised, roomId);
            lobbyView.notifyRoomClosed(roomId);
            return true;
        }

        // Lobby state: just detach; close the room only when it becomes
        // empty (or was already closed for some other reason).
        room.detachPlayer(normalised);
        lobbyView.notifyRoomLeft(normalised, roomId);
        if (room.getPlayers().isEmpty() || !room.isOpen()) {
            roomDirectory.closeRoom(roomId);
            lobbyView.notifyRoomClosed(roomId);
            return true;
        }
        lobbyView.notifyRoomUpdated(room.toSummaryView());
        return true;
    }

    @Override
    public void markReady(String nickname, RoomId roomId, boolean ready) {
        String normalised = IdentityNormalizer.normalizeNickname(nickname);
        GameRoomContext room = findRoomOrNotify(roomId, normalised);
        if (room == null) return;
        try {
            room.setPlayerReady(normalised, ready);
            lobbyView.notifyRoomReadyChanged(normalised, roomId, ready);
            lobbyView.notifyRoomUpdated(room.toSummaryView());
        } catch (IllegalArgumentException ex) {
            lobbyView.notifyLobbyError(normalised, ex.getMessage());
        }
    }
@Override
public void startRoom(String nickname, RoomId roomId) {
    String normalised = IdentityNormalizer.normalizeNickname(nickname);
    GameRoomContext room = findRoomOrNotify(roomId, normalised);
    if (room == null) return;
    if (!room.getOwnerNickname().equals(normalised)) {
        lobbyView.notifyLobbyError(normalised, "Only the host can start the room.");
        return;
    }
    if (!room.canHostStartNow()) {
        lobbyView.notifyLobbyError(normalised, "Not enough ready players to start.");
        return;
    }

    room.setInGame();
    lobbyView.notifyRoomStarted(roomId);
    lobbyView.notifyRoomUpdated(room.toSummaryView());

    launchGame(room);
}

@Override
public boolean reconnect(String nickname, RoomId roomId) {
    String normalised = IdentityNormalizer.normalizeNickname(nickname);
    Optional<RoomId> zombieRoom = connectionRegistry.getZombieRoomFor(normalised);

    if (zombieRoom.isPresent() && zombieRoom.get().equals(roomId)) {
        // Verify the room still exists in the directory. If everyone left
        // and the room was destroyed, the zombie marker is stale — clear
        // it and tell the client so they can fall back to lobby actions.
        if (roomDirectory.getRoom(roomId).isEmpty()) {
            connectionRegistry.clearZombieRoom(normalised);
            lobbyView.notifyLobbyError(normalised,
                    "Room " + roomId.value() + " no longer exists. "
                            + "It was destroyed after all players disconnected.");
            return false;
        }

        // Found a valid zombie session. Re-bind the current connection to this room.
        // Note: the current ConnectionId was already registered with the nickname
        // when the client sent the RECONNECT request (via ServerRequestDispatcher).
        // We just need to bind it to the room.
        connectionRegistry.getSinkInRoom(normalised, null) // get connection without room
                .ifPresent(sink -> {
                    // find the ConnectionId for this sink
                    connectionRegistry.getConnectionIds(normalised).forEach(cid -> {
                        if (connectionRegistry.getRoomOf(cid).isEmpty()) {
                            connectionRegistry.bindRoom(cid, roomId);
                        }
                    });
                });

        connectionRegistry.clearZombieRoom(normalised);

        // Notify everyone in the room
        MatchEventBroadcaster virtualView = new MatchEventBroadcaster(connectionRegistry, roomId);
        virtualView.notifyPlayerReconnected(normalised);

        System.out.println("[LobbyServiceImpl] Player " + normalised + " reconnected to room " + roomId.value());
        return true;
    }

    lobbyView.notifyLobbyError(normalised, "No disconnect session found for this room.");
    return false;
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
        RoomId roomId = room.getRoomId();
        List<String> nicks = room.getPlayers();

        try {
            // Wire the EventHandler to the network so setup and game events reach clients.
            MatchEventBroadcaster virtualView = new MatchEventBroadcaster(connectionRegistry, roomId);
            GameEventBroadcaster eventHandler =
                    new GameEventBroadcaster(virtualView, roomId);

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
