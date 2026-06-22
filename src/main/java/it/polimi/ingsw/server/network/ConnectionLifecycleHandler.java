package it.polimi.ingsw.server.network;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.server.match.ServerMatchEventBroadcaster;
import it.polimi.ingsw.shared.lobby.LobbyController;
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
 * pre-game → {@link LobbyController#leaveRoom} (auto re-promotes host);
 * in-game → marks the player offline so the round controller skips
 * their slots, suspends the match if only one player remains, and
 * arms a victory timer that declares the survivor winner on timeout.
 *
 * <p>Idempotent and never throws (callers are transport hooks with no
 * client to surface errors to). Transports MUST call
 * {@link #onConnectionLost(ConnectionId)} BEFORE removing the registry entry.
 *
 * @see ServerConnectionRegistry
 * @see GameRoomContext
 * @see ServerRoomDirectory
 */
public final class ConnectionLifecycleHandler {

    /** Seconds to wait while the match is suspended before declaring
     *  the lone survivor winner by timeout. */
    private static final long SUSPEND_TIMEOUT_SECONDS = ConfigLoader.getLong("match.suspend.timeout.seconds", 60);

    private final ServerConnectionRegistry connectionRegistry;
    private final ServerRoomDirectory roomDirectory;
    private final LobbyController lobbyController;
    private LobbyView lobbyView;

    private final ScheduledExecutorService suspendScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "suspend-timer");
                t.setDaemon(true);
                return t;
            });
    private final Map<RoomId, ScheduledFuture<?>> suspendTimers = new HashMap<>();

    /**
     * @param connectionRegistry shared connection registry used to resolve
     *                           nicknames, room bindings, and live-replacement checks
     * @param roomDirectory      shared room directory used to look up room
     *                           contexts and in-game controllers
     * @param lobbyController       used for the pre-game disconnect path
     *                           ({@link LobbyController#leaveRoom})
     * @throws NullPointerException if any argument is {@code null}
     */
    public ConnectionLifecycleHandler(
            ServerConnectionRegistry connectionRegistry,
            ServerRoomDirectory roomDirectory,
            LobbyController lobbyController
    ) {
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry, "connectionRegistry");
        this.roomDirectory = Objects.requireNonNull(roomDirectory, "roomDirectory");
        this.lobbyController = Objects.requireNonNull(lobbyController, "lobbyController");
    }

    /** Optional injection of a {@link LobbyView} so the handler can
     *  broadcast {@code ROOM_CLOSED} after a forced teardown. Tests
     *  may leave it unset. */
    public void setLobbyView(LobbyView lobbyView) {
        this.lobbyView = lobbyView;
    }

    /**
     * Called BEFORE the connection is removed from the registry — both
     * transports must invoke this before unregistering the dying
     * connection, since this method reads the nickname/room binding from
     * the registry.
     *
     * <p>No-op if {@code connectionId} is {@code null}, or if the
     * connection has no bound nickname/room (e.g. it died while still in
     * the global lobby with no room — there is nothing to react to). Also a
     * no-op if {@link #hasLiveReplacement} reports that the same player
     * already has another connection bound to this room — in that case the
     * "loss" is just a stale duplicate from a reconnect-before-detect race,
     * and reacting to it would incorrectly flip a present player offline.
     *
     * <p>Otherwise, branches on whether the room is in-game:
     * <ul>
     *   <li><b>In-game</b> (a {@link GameStateController} exists):
     *       broadcasts {@code PLAYER_DISCONNECTED}, recomputes how many
     *       members are still actively connected to the room (excluding
     *       this dying connection, which is still registered at this point),
     *       and:
     *       <ul>
     *         <li>if nobody remains, cancels any pending suspend timer,
     *             {@link GameStateController#terminateMatch}s with
     *             "All players disconnected.", closes the room, and sends
     *             {@code ROOM_CLOSED};</li>
     *         <li>if exactly one player remains, suspends the controller
     *             ({@link GameStateController#setSuspended}), broadcasts
     *             {@code MATCH_SUSPENDED}, and arms the suspend timer via
     *             {@link #startSuspendTimer} (see {@link #declareTimeoutWinner});</li>
     *         <li>if more than one player remains, neither branch fires —
     *             the match continues.</li>
     *       </ul>
     *       In all in-game cases, {@link GameStateController#markDisconnected}
     *       is called so subsequent rounds skip the disconnected player's
     *       turn slots.</li>
     *   <li><b>Pre-game</b> (no controller yet): delegates to
     *       {@link LobbyController#leaveRoom}, then — if the room still exists
     *       afterwards — broadcasts {@code MATCH_TERMINATED} ("A player
     *       disconnected during setup."), closes the room, and sends
     *       {@code ROOM_CLOSED}. (If the leaving player was not the last one,
     *       {@code leaveRoom} may have already closed the room via host
     *       re-promotion logic in {@code GameRoomContext}; this branch only
     *       fires the extra teardown notifications when the room is still
     *       present.)</li>
     * </ul>
     *
     * <p>Any {@link RuntimeException} during the above is caught and logged
     * to {@code System.err} — per the class contract, this method never
     * throws, since there is nobody on the wire to receive an error.
     *
     * @param connectionId the connection that was just lost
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
                ServerMatchEventBroadcaster broadcaster = new ServerMatchEventBroadcaster(connectionRegistry, roomId);
                broadcaster.notifyPlayerDisconnected(nickname);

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
                    broadcaster.notifyMatchSuspended();
                    startSuspendTimer(roomId);
                }

                // Mark offline so subsequent rounds skip the player's slot.
                activeController.get().markDisconnected(nickname);
            } else {
                // Pre-game: terminate the room if anyone drops during setup.
                lobbyController.leaveRoom(nickname, roomId);
                if (roomDirectory.getRoom(roomId).isPresent()) {
                    ServerMatchEventBroadcaster broadcaster =
                            new ServerMatchEventBroadcaster(connectionRegistry, roomId);
                    broadcaster.notifyMatchTerminated("A player disconnected during setup.");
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
     * Called by {@link it.polimi.ingsw.server.lobby.LobbyControllerImpl#reconnect}
     * (while holding the
     * controller's monitor — see that method's Javadoc) once the returning
     * player's connection is bound to {@code roomId}. Unconditionally marks
     * the player back online via
     * {@link GameStateController#setSuspended(boolean) setSuspended(false)}
     * and {@link GameStateController#markReconnected}.
     *
     * <p>If a suspend timer was pending for this room
     * ({@link #cancelSuspendTimer} returns {@code true}, meaning the match
     * had been suspended waiting for exactly this player), additionally
     * broadcasts {@code MATCH_RESUMED} and calls
     * {@link GameStateController#resendCurrentPrompt} so the reconnecting
     * player is re-sent whatever prompt (e.g. {@code PLACE_TOTEM},
     * {@code YOUR_TURN}) they missed while disconnected — without this, a
     * player who reconnects mid-suspend would otherwise be stuck waiting
     * for an event that already fired before they came back.
     *
     * <p>No-op if {@code nickname} or {@code roomId} is {@code null}, or if
     * the room has no controller (not in-game, or already torn down).
     *
     * @param nickname the reconnecting player
     * @param roomId   the room they reconnected to
     */
    public void onPlayerReconnected(String nickname, RoomId roomId) {
        if (nickname == null || roomId == null) return;
        Optional<GameStateController> ctrl = roomDirectory.getController(roomId);
        if (ctrl.isEmpty()) return;

        ctrl.get().setSuspended(false);
        ctrl.get().markReconnected(nickname);

        boolean hadSuspendTimer = cancelSuspendTimer(roomId);
        if (hadSuspendTimer) {
            ServerMatchEventBroadcaster broadcaster = new ServerMatchEventBroadcaster(connectionRegistry, roomId);
            broadcaster.notifyMatchResumed();
            // Re-send the pending prompt so the waiting player is never left
            // hanging if they missed their original PLACE_YOUR_TOTEM / YOUR_TURN.
            ctrl.get().resendCurrentPrompt();
        }
    }

    /**
     * Whether the given room no longer exists (its match has ended or the
     * room was otherwise torn down). Used at connect/reconnect time to
     * decide whether a returning player's "zombie room" marker is still
     * actionable or stale: if the room is gone, the marker is cleared and
     * the client is told the previous match ended instead of being offered
     * a reconnect.
     *
     * @param roomId room id to check, or {@code null}
     * @return {@code true} if {@code roomId} is {@code null} or no longer
     *         present in the room directory
     */
    public boolean roomNoLongerExists(RoomId roomId) {
        return roomId == null || roomDirectory.getRoom(roomId).isEmpty();
    }

    /**
     * True when {@code nickname} has another connection — different from the
     * dying {@code connectionId} — already bound to {@code roomId}. That means
     * the player reconnected before this connection's loss was detected, so the
     * loss must be ignored to avoid marking a present player offline.
     *
     * @param connectionId the connection whose loss is being processed
     * @param nickname     the connection's bound nickname
     * @param roomId       the connection's bound room
     * @return {@code true} if another live connection for {@code nickname}
     *         is already bound to {@code roomId}
     */
    private boolean hasLiveReplacement(ConnectionId connectionId, String nickname, RoomId roomId) {
        for (ConnectionId id : connectionRegistry.getConnectionIds(nickname)) {
            if (id.equals(connectionId)) continue;
            if (connectionRegistry.getRoomOf(id).map(roomId::equals).orElse(false)) return true;
        }
        return false;
    }

    // ── Suspend timer ─────────────────────────────────────────────────────

    /**
     * (Re)arms the suspend timer for {@code roomId}: any existing timer for
     * this room is cancelled first (so repeated suspensions don't stack
     * multiple pending timeouts), then a new one-shot task is scheduled on
     * {@link #suspendScheduler} to run {@link #declareTimeoutWinner} after
     * {@link #SUSPEND_TIMEOUT_SECONDS} (configurable via
     * {@code match.suspend.timeout.seconds}, default 60).
     *
     * <p>Access to {@link #suspendTimers} is synchronised because this can
     * race with {@link #cancelSuspendTimer} called from
     * {@link #onPlayerReconnected} on a different thread.
     *
     * @param roomId the room whose lone remaining player is being waited on
     */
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

    /**
     * Cancels and removes the pending suspend timer for {@code roomId}, if
     * any. Called both when the match needs to be torn down immediately
     * (everyone disconnected — {@link #onConnectionLost}) and when the
     * suspended player reconnects in time ({@link #onPlayerReconnected}).
     *
     * @param roomId room whose timer to cancel
     * @return {@code true} if a timer was actually pending and cancelled;
     *         {@code false} if there was none
     */
    private boolean cancelSuspendTimer(RoomId roomId) {
        synchronized (suspendTimers) {
            ScheduledFuture<?> existing = suspendTimers.remove(roomId);
            if (existing == null) return false;
            existing.cancel(false);
            return true;
        }
    }

    /**
     * Runs on the {@code suspend-timer} scheduler thread when a suspended
     * match's timeout expires without the disconnected player reconnecting.
     *
     * <p>Removes the (already-fired) timer entry, then — if the room and its
     * controller still exist (they may have been torn down in the meantime
     * by a concurrent {@link #onConnectionLost}) — determines the sole
     * remaining connected player via {@link #findSoleSurvivor} and calls
     * {@link GameStateController#terminateMatch} with a reason naming that
     * survivor as the winner (or a generic timeout message if no survivor
     * could be identified, e.g. they also disconnected in the meantime).
     * Finally closes the room and sends {@code ROOM_CLOSED}, in a
     * {@code finally} block so the room is closed even if
     * {@code terminateMatch} throws.
     *
     * @param roomId the suspended room whose grace period expired
     */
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

    /**
     * Finds the one player in {@code room} that still has a connection
     * bound to {@code roomId} — i.e. the survivor a suspend-timeout victory
     * should be awarded to.
     *
     * @param room   room context to scan for members
     * @param roomId room id each member's connections are checked against
     * @return the nickname of the sole connected player, or {@code null} if
     *         none of the room's players currently have a connection bound
     *         to this room (e.g. the survivor also disconnected before the
     *         timer fired)
     */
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

    /**
     * Counts how many of {@code roomContext}'s players currently have at
     * least one connection bound to {@code roomId}. Used by
     * {@link #onConnectionLost} to decide whether the room is now empty,
     * down to one player (suspend), or still has multiple active players
     * (no special action).
     *
     * <p>Each player contributes at most 1 to the count even if they have
     * multiple connections bound to this room (the inner loop breaks on the
     * first match) — this counts <em>players</em>, not connections.
     *
     * @param roomContext the room to scan, or {@code null}
     * @param roomId      room id each member's connections are checked against
     * @return the number of distinct players with a live connection bound
     *         to {@code roomId}; {@code 0} if {@code roomContext} is {@code null}
     */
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
