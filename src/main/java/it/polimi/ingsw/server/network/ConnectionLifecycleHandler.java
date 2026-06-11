package it.polimi.ingsw.server.network;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.server.match.ServerMatchEventBroadcaster;
import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Reacts to a connection loss (TCP close / RMI heartbeat timeout):
 * pre-game → {@link LobbyService#leaveRoom} (auto re-promotes host);
 * in-game → marks the player offline so the round controller skips
 * their slots, suspends the match if only one player remains, and
 * arms a victory timer that declares the survivor winner on timeout.
 *
 * <p>Idempotent and never throws (callers are transport hooks with no
 * client to surface errors to). Transports MUST call
 * {@link #onConnectionLost(ConnectionId)} BEFORE removing the registry entry.
 */
public final class ConnectionLifecycleHandler {

    /** Seconds to wait while the match is suspended before declaring
     *  the lone survivor winner by timeout. */
    private static final long SUSPEND_TIMEOUT_SECONDS =
            ConfigLoader.getLong("match.suspend.timeout.seconds", 60);

    private final ServerConnectionRegistry connectionRegistry;
    private final ServerRoomDirectory roomDirectory;
    private final LobbyService lobbyService;
    private LobbyView lobbyView;

    private final ScheduledExecutorService suspendScheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "suspend-timer");
                t.setDaemon(true);
                return t;
            });
    private final Map<RoomId, ScheduledFuture<?>> suspendTimers = new HashMap<>();

    public ConnectionLifecycleHandler(
            ServerConnectionRegistry connectionRegistry,
            ServerRoomDirectory roomDirectory,
            LobbyService lobbyService
    ) {
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry, "connectionRegistry");
        this.roomDirectory = Objects.requireNonNull(roomDirectory, "roomDirectory");
        this.lobbyService = Objects.requireNonNull(lobbyService, "lobbyService");
    }

    /** Optional injection of a {@link LobbyView} so the handler can
     *  broadcast {@code ROOM_CLOSED} after a forced teardown. Tests
     *  may leave it unset. */
    public void setLobbyView(LobbyView lobbyView) {
        this.lobbyView = lobbyView;
    }

    /**
     * Called BEFORE the connection is removed from the registry.
     * Looks up nickname and current room, then either ejects the
     * player from the pre-game lobby or marks them offline in the
     * active game and adjusts the suspend/terminate state.
     */
    public void onConnectionLost(ConnectionId connectionId) {
        if (connectionId == null) return;

        Optional<String> nicknameOpt = connectionRegistry.getNickname(connectionId);
        Optional<RoomId> roomOpt = connectionRegistry.getRoomOf(connectionId);
        if (nicknameOpt.isEmpty() || roomOpt.isEmpty()) return;

        String nickname = nicknameOpt.get();
        RoomId roomId = roomOpt.get();

        // The player may have already reconnected on a fresh connection
        // (e.g. after switching transport): if another connection for this
        // nickname is already bound to the same room, this dying id is a stale
        // leftover. Skip the disconnect propagation so a reconnected player is
        // not flipped back offline — the transport still removes the stale entry.
        if (hasLiveReplacement(connectionId, nickname, roomId)) return;

        Optional<GameStateController> activeController = roomDirectory.getController(roomId);
        Optional<GameRoomContext> roomContext = roomDirectory.getRoom(roomId);

        try {
            if (activeController.isPresent()) {
                ServerMatchEventBroadcaster virtualView =
                        new ServerMatchEventBroadcaster(connectionRegistry, roomId);
                virtualView.notifyPlayerDisconnected(nickname);

                // Count members still connected to this room, excluding
                // the dying connection (which is still registered here).
                long activeCount = countActiveInRoom(roomContext.orElse(null), roomId) - 1;

                if (activeCount <= 0) {
                    cancelSuspendTimer(roomId);
                    activeController.get().terminateMatch("All players disconnected.");
                    roomDirectory.closeRoom(roomId);
                    if (lobbyView != null) lobbyView.notifyRoomClosed(roomId);
                } else if (activeCount == 1) {
                    activeController.get().setSuspended(true);
                    virtualView.notifyMatchSuspended();
                    startSuspendTimer(roomId);
                }

                // Mark offline so subsequent rounds skip the player's slot.
                activeController.get().markDisconnected(nickname);
            } else {
                // Pre-game: terminate the room if anyone drops during setup.
                lobbyService.leaveRoom(nickname, roomId);
                if (roomDirectory.getRoom(roomId).isPresent()) {
                    ServerMatchEventBroadcaster virtualView =
                            new ServerMatchEventBroadcaster(connectionRegistry, roomId);
                    virtualView.notifyMatchTerminated("A player disconnected during setup.");
                    roomDirectory.closeRoom(roomId);
                    if (lobbyView != null) lobbyView.notifyRoomClosed(roomId);
                }
            }
        } catch (RuntimeException ex) {
            System.err.println("[disconnect] Failed to propagate disconnect of "
                    + nickname + " in room " + roomId.value()
                    + ": " + ex.getMessage());
        }
    }

    /**
     * Called by {@link LobbyService#reconnect} once the new connection
     * is bound to the room. Cancels a pending suspend timer, marks
     * the player back online and tells everyone the match resumed
     * if it was suspended.
     */
    public void onPlayerReconnected(String nickname, RoomId roomId) {
        if (nickname == null || roomId == null) return;
        Optional<GameStateController> ctrl = roomDirectory.getController(roomId);
        if (ctrl.isEmpty()) return;

        ctrl.get().setSuspended(false);
        ctrl.get().markReconnected(nickname);

        boolean hadSuspendTimer = cancelSuspendTimer(roomId);
        if (hadSuspendTimer) {
            ServerMatchEventBroadcaster virtualView =
                    new ServerMatchEventBroadcaster(connectionRegistry, roomId);
            virtualView.notifyMatchResumed();
            // Re-send the pending prompt so the waiting player is never left
            // hanging if they missed their original PLACE_YOUR_TOTEM / YOUR_TURN.
            ctrl.get().resendCurrentPrompt();
        }
    }

    /**
     * Whether the given room no longer exists (its match has ended). Used
     * at connect time to decide if a returning player can rejoin.
     */
    public boolean roomNoLongerExists(RoomId roomId) {
        return roomId == null || roomDirectory.getRoom(roomId).isEmpty();
    }

    /**
     * True when {@code nickname} has another connection — different from the
     * dying {@code connectionId} — already bound to {@code roomId}. That means
     * the player reconnected before this connection's loss was detected, so the
     * loss must be ignored to avoid marking a present player offline.
     */
    private boolean hasLiveReplacement(ConnectionId connectionId, String nickname, RoomId roomId) {
        for (ConnectionId id : connectionRegistry.getConnectionIds(nickname)) {
            if (id.equals(connectionId)) continue;
            if (connectionRegistry.getRoomOf(id).map(roomId::equals).orElse(false)) return true;
        }
        return false;
    }

    // ── Suspend timer ─────────────────────────────────────────────────────

    private void startSuspendTimer(RoomId roomId) {
        synchronized (suspendTimers) {
            ScheduledFuture<?> existing = suspendTimers.remove(roomId);
            if (existing != null) existing.cancel(false);
            ScheduledFuture<?> task = suspendScheduler.schedule(
                    () -> declareTimeoutWinner(roomId),
                    SUSPEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            suspendTimers.put(roomId, task);
        }
    }

    /** Returns true if a timer was actually cancelled. */
    private boolean cancelSuspendTimer(RoomId roomId) {
        synchronized (suspendTimers) {
            ScheduledFuture<?> existing = suspendTimers.remove(roomId);
            if (existing == null) return false;
            existing.cancel(false);
            return true;
        }
    }

    private void declareTimeoutWinner(RoomId roomId) {
        synchronized (suspendTimers) {
            suspendTimers.remove(roomId);
        }
        Optional<GameStateController> ctrl = roomDirectory.getController(roomId);
        Optional<GameRoomContext> roomCtx = roomDirectory.getRoom(roomId);
        if (ctrl.isEmpty() || roomCtx.isEmpty()) return;

        String survivor = findSoleSurvivor(roomCtx.get(), roomId);
        String reason = (survivor == null)
                ? "Suspend timeout expired."
                : "Suspend timeout expired — winner: " + survivor + ".";
        try {
            ctrl.get().terminateMatch(reason);
        } finally {
            roomDirectory.closeRoom(roomId);
            if (lobbyView != null) lobbyView.notifyRoomClosed(roomId);
        }
    }

    private String findSoleSurvivor(GameRoomContext room, RoomId roomId) {
        for (String nick : room.getPlayers()) {
            Set<ConnectionId> ids = connectionRegistry.getConnectionIds(nick);
            for (ConnectionId id : ids) {
                if (connectionRegistry.getRoomOf(id).map(r -> r.equals(roomId)).orElse(false)) {
                    return nick;
                }
            }
        }
        return null;
    }

    private long countActiveInRoom(GameRoomContext roomContext, RoomId roomId) {
        if (roomContext == null) return 0;
        long count = 0;
        for (String p : roomContext.getPlayers()) {
            Set<ConnectionId> ids = connectionRegistry.getConnectionIds(p);
            for (ConnectionId id : ids) {
                if (connectionRegistry.getRoomOf(id).map(r -> r.equals(roomId)).orElse(false)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }
}