package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.server.db.ResultRepository;
import it.polimi.ingsw.server.db.NoOpResultRepository;
import it.polimi.ingsw.server.match.GameEventAccumulator;
import it.polimi.ingsw.server.match.ServerMatchEventBroadcaster;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.shared.lobby.*;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.game.utility.ConfigLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Lobby service: room lifecycle. {@link #startRoom} marks the room
 * in-game, builds the game state via {@link PreparationController},
 * wires a {@link GameStateController} to a {@link GameEventAccumulator},
 * and stores it in {@link ServerRoomDirectory} so subsequent in-game
 * requests can be routed.
 */
public class LobbyServiceImpl implements LobbyService {

    private static final int MIN_PLAYERS_TO_START = ConfigLoader.getInt("room.players.min", 2);
    private static final int MIN_TARGET_PLAYERS = ConfigLoader.getInt("room.players.min", 2);
    private static final int MAX_TARGET_PLAYERS = ConfigLoader.getInt("room.players.max", 5);

    private final ServerRoomDirectory roomDirectory;
    private final LobbyView lobbyView;
    private final ServerConnectionRegistry connectionRegistry;
    private final ResultRepository resultRepository;
    /** Set by the bootstrap after construction (cyclic dependency). */
    private ConnectionLifecycleHandler lifecycleHandler;

    /** Convenience constructor for setups without a persistent database. */
    public LobbyServiceImpl(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry
    ) {
        this(roomDirectory, lobbyView, connectionRegistry, new NoOpResultRepository());
    }

    public LobbyServiceImpl(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry,
            ResultRepository resultRepository
    ) {
        this.roomDirectory = Objects.requireNonNull(roomDirectory, "roomDirectory cannot be null");
        this.lobbyView = Objects.requireNonNull(lobbyView, "lobbyView cannot be null");
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry, "connectionRegistry cannot be null");
        this.resultRepository = Objects.requireNonNull(resultRepository, "resultRepository cannot be null");
    }

    public void setLifecycleHandler(ConnectionLifecycleHandler handler) {
        this.lifecycleHandler = handler;
    }

    // ── LobbyService ───────────────────────────────────────────────────────

    @Override
    public RoomId createRoom(CreateRoomRequest request) {
        Objects.requireNonNull(request, "request cannot be null");
        validateTargetPlayers(request.targetPlayers());

        // Moving on to a new room while still tied to a dropped match is a
        // voluntary leave of that old room.
        detachFromZombieRoom(request.ownerNickname(), null);

        // Nickname uniqueness among active connections is enforced by the registry at accept time.
        GameRoomContext room = roomDirectory.openRoom(
                request.ownerNickname(), request.targetPlayers(), MIN_PLAYERS_TO_START);
        lobbyView.notifyRoomCreated(room.toSummaryView());
        // Explicit ROOM_JOINED so the creator's client switches to the
        // waiting-room scene without relying on containsMe(summary).
        lobbyView.notifyRoomJoined(request.ownerNickname(), room.getRoomId());

        System.out.println("[LobbyServiceImpl] Room created: " + room.getRoomId().value()
                + " (owner " + request.ownerNickname()
                + ", targetPlayers=" + request.targetPlayers() + ")");

        return room.getRoomId();
    }

    @Override
    public boolean joinRoom(JoinRoomRequest request) {
        Objects.requireNonNull(request, "request cannot be null");

        // Canonicalise once: registry, room context and broadcasters all key on lower-case.
        String nickname = IdentityNormalizer.normalizeNickname(request.nickname());

        // Joining a different room while still tied to a dropped match is a
        // voluntary leave of that old room.
        detachFromZombieRoom(nickname, request.roomId());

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

    /**
     * If the player still carries a zombie marker for a different room — a match
     * they dropped from — moving on to another room (or declining the reconnect)
     * counts as a voluntary leave: detach them from that old room and clear the
     * marker so they are never tied to two rooms at once. Stale markers (the old
     * room already gone) are simply cleared.
     */
    private void detachFromZombieRoom(String rawNickname, RoomId joining) {
        String nickname = IdentityNormalizer.normalizeNickname(rawNickname);
        Optional<RoomId> zombie = connectionRegistry.getZombieRoomFor(nickname);
        if (zombie.isEmpty() || zombie.get().equals(joining)) return;
        RoomId old = zombie.get();
        if (roomDirectory.getRoom(old).isPresent()) {
            leaveRoom(nickname, old);
        } else {
            connectionRegistry.clearZombieRoom(nickname);
        }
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

            // Hold the controller lock for the whole reconnect window so no
            // action handler can fire events between bindRoom and snapshot.
            GameStateController ctrl = roomDirectory.getController(roomId).orElse(null);
            if (ctrl == null) {
                lobbyView.notifyLobbyError(normalised,
                        "Internal error: match controller missing for room " + roomId.value() + ".");
                return false;
            }

            synchronized (ctrl) {
                // The new ConnectionId was already registered (RECONNECT request);
                // here we bind any still-unbound one for this nickname to the room.
                for (ConnectionId cid : connectionRegistry.getConnectionIds(normalised)) {
                    if (connectionRegistry.getRoomOf(cid).isEmpty()) {
                        connectionRegistry.bindRoom(cid, roomId);
                    }
                }

                connectionRegistry.clearZombieRoom(normalised);

                // Notify everyone in the room and let the lifecycle handler
                // cancel the suspend timer and mark the player back online.
                ServerMatchEventBroadcaster virtualView = new ServerMatchEventBroadcaster(connectionRegistry, roomId);
                virtualView.notifyPlayerReconnected(normalised);
                if (lifecycleHandler != null) {
                    lifecycleHandler.onPlayerReconnected(normalised, roomId);
                }

                // Re-enter the in-game room on the client's lobby model: the room
                // is IN_GAME so it is absent from its refreshed open-room list, and
                // without this its currentRoom stays null and the game view never
                // activates. Must precede the snapshot so the view is already in
                // game mode when it arrives.
                roomDirectory.getRoom(roomId)
                        .ifPresent(room -> lobbyView.notifyRoomUpdated(room.toSummaryView()));

                // Send a full game-state snapshot so the reconnecting client can
                // rebuild its model without having missed every past event.
                ctrl.sendReconnectSnapshot(normalised);
            }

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
            ServerMatchEventBroadcaster virtualView = new ServerMatchEventBroadcaster(connectionRegistry, roomId);
            GameEventAccumulator eventHandler =
                    new GameEventAccumulator(virtualView, roomId);

            // Build dashboard and deck. Do NOT broadcast yet — the controller
            // must be stored before PREPARATION_COMPLETE reaches clients so that
            // the very first response (COLOR_CHOICE) can be routed correctly.
            PreparationController prep = new PreparationController(nicks.size(), nicks, eventHandler);
            PreparationController.GameSetup setup = prep.prepareState();
            List<Player> players = new ArrayList<>(setup.players);

            // Create, wire and store the controller BEFORE broadcasting.
            GameStateController ctrl =
                    new GameStateController(players, setup.dashboard, eventHandler, resultRepository);
            ctrl.setRoomId(roomId);
            ctrl.setOnGameCompletedCallback(() -> {
                for (String nick : nicks) {
                    connectionRegistry.clearZombieRoom(nick);
                }
                roomDirectory.closeRoom(roomId);
                lobbyView.notifyRoomClosed(roomId);
            });
            roomDirectory.storeController(roomId, ctrl);

            // FA4: set the room in-game only AFTER the controller is stored.
            // This ensures that getControllerForPlayer (which checks isInGame)
            // never finds a room that doesn't have its controller registered yet.
            room.setInGame();
            lobbyView.notifyRoomStarted(roomId);
            lobbyView.notifyRoomUpdated(room.toSummaryView());

            // Now safe to tell clients the game is ready.
            prep.broadcastSetup(setup);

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