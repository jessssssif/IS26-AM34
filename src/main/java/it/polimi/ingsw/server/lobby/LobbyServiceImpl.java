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

    /**
     * @param roomDirectory      shared directory of room contexts and (once
     *                           in-game) their controllers
     * @param lobbyView          push surface for lobby lifecycle notifications
     * @param connectionRegistry shared connection registry used to resolve
     *                           zombie rooms and clear stale bindings
     * @param resultRepository   persistence target passed to each room's
     *                           {@link GameStateController} on
     *                           {@link #launchGame}
     * @throws NullPointerException if any argument is {@code null}
     */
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

    /**
     * Wires the {@link ConnectionLifecycleHandler} this service notifies on
     * a successful {@link #reconnect}, so the handler can cancel a pending
     * suspend timer for the reconnecting player.
     *
     * <p>Set by {@code ServerMain} after construction to resolve a cyclic
     * dependency: the lifecycle handler needs a reference to this service
     * (for pre-game disconnects, see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1) and this service needs
     * a reference back to the handler. Until this is called,
     * {@link #reconnect} skips the {@code onPlayerReconnected} callback.
     *
     * @param handler the lifecycle handler to notify on reconnect
     */
    public void setLifecycleHandler(ConnectionLifecycleHandler handler) {
        this.lifecycleHandler = handler;
    }

    // ── LobbyService ───────────────────────────────────────────────────────

    /**
     * Creates a new room owned by {@code request.ownerNickname()}.
     *
     * <p>Before opening the room, {@link #detachFromZombieRoom} is invoked:
     * if the requester still carries a "zombie" marker from a previous,
     * now-abandoned match, creating a brand-new room is treated as a
     * voluntary leave of that old room (see &sect;8.1 of the architecture
     * doc for the disconnect/zombie-room model). On success this sends
     * {@code ROOM_CREATED} (to the lobby and the new room) and an explicit
     * {@code ROOM_JOINED} for the creator, so the creator's client switches
     * to the waiting-room scene without relying on scanning the room
     * summary for "do I belong to this room".
     *
     * @param request creation request; {@code targetPlayers} must be within
     *                {@code [room.players.min, room.players.max]}
     * @return the newly-created room's id
     * @throws NullPointerException     if {@code request} is {@code null}
     * @throws IllegalArgumentException if {@code targetPlayers} is out of range
     */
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

    /**
     * Attaches {@code request.nickname()} to the room
     * {@code request.roomId()}.
     *
     * <p>As with {@link #createRoom}, any zombie-room marker for this
     * nickname is resolved first via {@link #detachFromZombieRoom} (joining
     * a different room is a voluntary leave of the old one). The nickname
     * is normalised once up front since the registry, room context, and
     * broadcasters all key on the lower-case canonical form.
     *
     * <p>On success this sends {@code ROOM_JOINED} and {@code ROOM_UPDATED}.
     * On failure — room not found, or {@link GameRoomContext#attachPlayer}
     * rejects the attach (room full, room not open, or a duplicate
     * nickname already in the room — the per-room uniqueness rule from
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.2) — a
     * {@code LOBBY_ERROR} is sent to the requester instead and this returns
     * {@code false}.
     *
     * @param request join request
     * @return {@code true} if the player was attached; {@code false} if the
     *         room was not found or the attach was rejected
     * @throws NullPointerException if {@code request} is {@code null}
     */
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

    /**
     * Removes {@code nickname} from {@code roomId}, with different behaviour
     * depending on whether the room is still in the lobby or already
     * in-game.
     *
     * <p><b>In-game</b> (a {@link GameStateController} exists for this
     * room): the domain model cannot continue with a missing player, so the
     * whole match is torn down via
     * {@link GameStateController#terminateMatch}. Every player still in the
     * room — including any zombie sessions of players who had already
     * disconnected — has their zombie-room marker cleared via
     * {@link ServerConnectionRegistry#clearZombieRoom}, the room is closed,
     * and {@code ROOM_LEFT} + {@code ROOM_CLOSED} are sent.
     *
     * <p><b>Lobby</b> (no controller yet): the player is simply detached via
     * {@link GameRoomContext#detachPlayer}. If the room becomes empty, or
     * was already marked not-open for some other reason, the room is
     * closed ({@code ROOM_CLOSED}); otherwise {@code ROOM_UPDATED} is sent
     * with the room's new summary. {@link GameRoomContext#detachPlayer}
     * itself handles host re-promotion when the departing player was the
     * host (see &sect;8.1 of the architecture doc) — this method does not
     * duplicate that logic.
     *
     * @param nickname player leaving; normalised before use
     * @param roomId   room to leave
     * @return {@code true} if the leave was processed (room found and the
     *         player was a member); {@code false} if the room was not found
     *         or the player was not a member of it
     */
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

    /**
     * Toggles {@code nickname}'s ready flag in {@code roomId}.
     *
     * <p>On success sends {@code ROOM_READY_CHANGED} followed by
     * {@code ROOM_UPDATED}. If the room is not found, or
     * {@link GameRoomContext#setPlayerReady} rejects the change (e.g.
     * {@code nickname} is not a member of the room), a
     * {@code LOBBY_ERROR} is sent instead and this method otherwise returns
     * normally.
     *
     * @param nickname player toggling ready; normalised before use
     * @param roomId   target room
     * @param ready    new ready state
     */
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

    /**
     * Host-only request to transition {@code roomId} from lobby to in-game.
     *
     * <p>Validates, in order: the room exists; {@code nickname} (normalised)
     * is the room's owner ({@code "Only the host can start the room."} if
     * not); and {@link GameRoomContext#canHostStartNow()} is satisfied
     * ({@code "Not enough ready players to start."} if not). Any failed
     * check sends a {@code LOBBY_ERROR} and returns without starting the
     * game. If all checks pass, delegates to {@link #launchGame}, which
     * performs the actual lobby&rarr;in-game transition described in
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;7.3 and &sect;8 step 3.
     *
     * @param nickname requester; normalised before use
     * @param roomId   room to start
     */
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

    /**
     * Re-attaches a previously-disconnected player to an in-progress match
     * in {@code roomId}, as part of the FA4 resilience flow (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1).
     *
     * <p>Succeeds only if {@code nickname} currently carries a zombie-room
     * marker (set when the player's last connection was lost mid-game) that
     * points at exactly {@code roomId}. Otherwise sends
     * {@code "No disconnect session found for this room."} and returns
     * {@code false}.
     *
     * <p>If the marker matches:
     * <ul>
     *   <li>If the room no longer exists in the directory (everyone left
     *       and it was torn down), the stale marker is cleared, a
     *       {@code LOBBY_ERROR} explaining the match ended is sent, and this
     *       returns {@code false}.</li>
     *   <li>Otherwise the whole reconnect sequence runs <b>while holding the
     *       controller's monitor</b> ({@code synchronized (ctrl)}), so no
     *       in-flight action handler can emit events to this player between
     *       re-binding the connection and sending the snapshot:
     *       <ol>
     *         <li>any of this nickname's connections not yet bound to a room
     *             are bound to {@code roomId} via
     *             {@link ServerConnectionRegistry#bindRoom};</li>
     *         <li>the zombie marker is cleared;</li>
     *         <li>{@code PLAYER_RECONNECTED} is broadcast to the room, and
     *             {@link ConnectionLifecycleHandler#onPlayerReconnected} (if
     *             a handler was set via {@link #setLifecycleHandler}) cancels
     *             the pending suspend timer and marks the player online
     *             again;</li>
     *         <li>{@code ROOM_UPDATED} is sent so the client's lobby model
     *             re-enters the in-game room — required because an
     *             in-progress room is absent from the open-rooms list, so
     *             without this the client's {@code currentRoom} would stay
     *             {@code null};</li>
     *         <li>finally, {@link GameStateController#sendReconnectSnapshot}
     *             sends a full game-state snapshot so the client can rebuild
     *             its model without having observed the events it
     *             missed.</li>
     *       </ol>
     *   </li>
     * </ul>
     *
     * @param nickname reconnecting player; normalised before use
     * @param roomId   room to reconnect to; must match the player's zombie marker
     * @return {@code true} if the reconnect succeeded; {@code false} otherwise
     */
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

    /**
     * @return summaries of every room currently open for joining (lobby
     *         state, not yet started, not full) — directly the response to
     *         {@code LIST_OPEN_ROOMS}
     */
    @Override
    public List<RoomSummaryView> listOpenRooms() {
        return roomDirectory.getOpenRooms().stream()
                .map(GameRoomContext::toSummaryView)
                .toList();
    }
    // ── Game initialisation ────────────────────────────────────────────────

    /**
     * Performs the lobby&rarr;in-game transition for {@code room}: builds
     * the game state, creates and wires the {@link GameStateController}, and
     * stores it in the room directory so subsequent in-game requests can be
     * routed to it (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;8 step 3).
     *
     * <p>Ordering is deliberate and load-bearing:
     * <ol>
     *   <li>A {@link ServerMatchEventBroadcaster} and
     *       {@link GameEventAccumulator} are created first so the
     *       {@link PreparationController} and {@link GameStateController}
     *       can be wired to them, but {@link PreparationController#prepareState}
     *       does <em>not</em> broadcast yet.</li>
     *   <li>Player objects are built with the real nicknames from the room
     *       so {@link GameStateController#handleColorChoice} (and other
     *       handlers) can match incoming requests by nickname with no
     *       additional lookup.</li>
     *   <li>The controller is constructed, wired with
     *       {@code onGameCompletedCallback} (clears every player's zombie
     *       marker, closes the room, sends {@code ROOM_CLOSED} — the
     *       teardown step of &sect;8), and stored via
     *       {@link ServerRoomDirectory#storeController} <em>before</em> the
     *       room is marked in-game.</li>
     *   <li>Only after the controller is stored is {@code room.setInGame()}
     *       called. This ordering matters: a request routed to this room
     *       while it is marked in-game but before the controller is stored
     *       would find no controller. {@code setInGame()} first would create
     *       exactly that window.</li>
     *   <li>{@code ROOM_STARTED} and {@code ROOM_UPDATED} are sent, and only
     *       then is {@link PreparationController#broadcastSetup} called —
     *       clients must not be told the game is ready before the controller
     *       can answer their first request.</li>
     * </ol>
     *
     * <p>Any exception during setup is caught, logged, and reported via
     * {@code LOBBY_ERROR} with no recipient (server-side failure) — the room
     * is left in its pre-launch lobby state.
     *
     * @param room the room being started; must be in lobby state with
     *             {@link GameRoomContext#canHostStartNow()} already verified
     *             by the caller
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

    /**
     * @throws IllegalArgumentException if {@code n} is outside
     *         {@code [room.players.min, room.players.max]} (configured via
     *         {@code config.properties}, default {@code [2, 5]})
     */
    private static void validateTargetPlayers(int n) {
        if (n < MIN_TARGET_PLAYERS || n > MAX_TARGET_PLAYERS)
            throw new IllegalArgumentException(
                    "targetPlayers must be in [" + MIN_TARGET_PLAYERS
                            + ", " + MAX_TARGET_PLAYERS + "]");
    }

    /**
     * Looks up {@code roomId} in the directory, sending a
     * {@code LOBBY_ERROR} ("Room not found: ...") to
     * {@code recipientNickname} if it does not exist.
     *
     * @param roomId            room to look up
     * @param recipientNickname who to notify if the room is missing
     * @return the room context, or {@code null} if not found (after
     *         notifying the recipient)
     * @throws NullPointerException if {@code roomId} is {@code null}
     */
    private GameRoomContext findRoomOrNotify(RoomId roomId, String recipientNickname) {
        Objects.requireNonNull(roomId, "roomId cannot be null");
        GameRoomContext room = roomDirectory.getRoom(roomId).orElse(null);
        if (room == null)
            lobbyView.notifyLobbyError(recipientNickname, "Room not found: " + roomId.value());
        return room;
    }
}