package it.polimi.ingsw.server.network;

import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.game.utility.ConfigLoader;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Runtime container for one room/match: tracks membership, ready flags,
 * the host, and lobby/in-game/closed state.
 *
 * <p>Per-method {@code synchronized} is used for the single-step mutators
 * and queries below (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;7.3:
 * {@code LobbyServiceImpl.startRoom}/{@code leaveRoom} additionally wrap
 * their multi-step transitions in {@code synchronized (room)} blocks so a
 * concurrent request cannot invalidate a precondition between the check and
 * the action — this class's own synchronization handles the remaining
 * single-step operations).
 *
 * <p>All player-identifying methods normalise their {@code nickname}
 * argument via {@link IdentityNormalizer#normalizeNickname}, so callers may
 * pass any casing.
 */
public class GameRoomContext {

    private final RoomId roomId;
    private String ownerNickname;
    private final int targetPlayers;
    private final int minimumPlayersToStart;
    private final Map<String, Boolean> playersReady = new LinkedHashMap<>();
    private RoomState state = RoomState.OPEN;

    private static final int ROOM_MIN_PLAYERS = ConfigLoader.getInt("room.players.min", 2);
    private static final int ROOM_MAX_PLAYERS = ConfigLoader.getInt("room.players.max", 5);

    /**
     * Creates a new, open room with {@code ownerNickname} as its sole
     * member and host, with a ready flag of {@code false}.
     *
     * @param roomId                this room's id
     * @param ownerNickname         the host; normalised before storage
     * @param targetPlayers         desired final player count; must be in
     *                              {@code [room.players.min, room.players.max]}
     * @param minimumPlayersToStart minimum ready players required by
     *                              {@link #canHostStartNow()}; must be in
     *                              {@code [room.players.min, targetPlayers]}
     * @throws NullPointerException     if {@code roomId} is {@code null}
     * @throws IllegalArgumentException if {@code targetPlayers} or
     *         {@code minimumPlayersToStart} are out of the ranges above
     */
    public GameRoomContext(
            RoomId roomId,
            String ownerNickname,
            int targetPlayers,
            int minimumPlayersToStart
    ) {
        if (targetPlayers < ROOM_MIN_PLAYERS || targetPlayers > ROOM_MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "targetPlayers must be in [" + ROOM_MIN_PLAYERS + ", " + ROOM_MAX_PLAYERS + "]");
        }
        if (minimumPlayersToStart < ROOM_MIN_PLAYERS || minimumPlayersToStart > targetPlayers) {
            throw new IllegalArgumentException(
                    "minimumPlayersToStart must be in [" + ROOM_MIN_PLAYERS + ", targetPlayers]"
            );
        }
        this.roomId = Objects.requireNonNull(roomId, "roomId cannot be null");
        this.ownerNickname = requireNickname(ownerNickname);
        this.targetPlayers = targetPlayers;
        this.minimumPlayersToStart = minimumPlayersToStart;
        this.playersReady.put(this.ownerNickname, false);
    }

    public RoomId getRoomId() {
        return roomId;
    }

    public String getOwnerNickname() {
        return ownerNickname;
    }

    public int getTargetPlayers() {
        return targetPlayers;
    }

    /**
     * Whether the host can start the match right now.
     *
     * @return {@code true} if the room is {@link #isOpen()}, has at least
     *         {@code minimumPlayersToStart} members, and <em>every</em>
     *         current member (not just the minimum) has flipped their
     *         ready flag to {@code true}
     */
    public synchronized boolean canHostStartNow() {
        if (!isOpen()) {
            return false;
        }
        if (playersReady.size() < minimumPlayersToStart) {
            return false;
        }
        // Every player currently in the room must have flipped ready=true.
        long readyCount = playersReady.values().stream().filter(Boolean::booleanValue).count();
        return readyCount == playersReady.size();
    }

    /**
     * Adds {@code nickname} to the room with ready flag {@code false}.
     *
     * <p>This is the single enforcement point of the per-room nickname
     * uniqueness invariant described in
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.2: a nickname already
     * present in this room (after normalisation) is rejected, regardless of
     * whether it belongs to the same or a different connection.
     *
     * @param nickname player joining; normalised before use
     * @throws IllegalStateException   if the room is not
     *         {@link #isOpen() open}, or if it is already at
     *         {@code targetPlayers} ("Room is full")
     * @throws IllegalArgumentException if {@code nickname} (normalised) is
     *         already a member of this room
     */
    public synchronized void attachPlayer(String nickname) {
        if (!isOpen()) {
            throw new IllegalStateException("Room is not open");
        }
        String normalizedNickname = requireNickname(nickname);
        if (playersReady.containsKey(normalizedNickname)) {
            throw new IllegalArgumentException("Player already in room: " + normalizedNickname);
        }
        if (playersReady.size() >= targetPlayers) {
            throw new IllegalStateException("Room is full");
        }
        playersReady.put(normalizedNickname, false);
    }

    /**
     * Removes {@code nickname} from the room.
     *
     * <p>No-op if {@code nickname} (normalised) is not a member. Otherwise:
     * <ul>
     *   <li>if the room becomes empty, it is
     *       {@link #setClosed() closed} — by design the room does not
     *       shrink {@code targetPlayers} when somebody drops out, but an
     *       empty room serves no purpose and is torn down;</li>
     *   <li>otherwise, if the departing player was the host, the next
     *       remaining player (in insertion order) is promoted to host —
     *       this is the "no client request needed" host re-promotion
     *       described in {@code docs/NETWORK_ARCHITECTURE.md}
     *       &sect;8.1.</li>
     * </ul>
     *
     * @param nickname player leaving; normalised before use
     */
    public synchronized void detachPlayer(String nickname) {
        String normalizedNickname = requireNickname(nickname);
        if (playersReady.remove(normalizedNickname) == null) {
            return;
        }
        if (playersReady.isEmpty()) {
            setClosed();
            return;
        }
        if (Objects.equals(ownerNickname, normalizedNickname)) {
            ownerNickname = playersReady.keySet().iterator().next();
        }
    }

    /**
     * Sets {@code nickname}'s ready flag.
     *
     * @param nickname player toggling ready; normalised before use
     * @param ready    new ready state
     * @throws IllegalArgumentException if {@code nickname} (normalised) is
     *         not a member of this room
     */
    public synchronized void setPlayerReady(String nickname, boolean ready) {
        String normalizedNickname = requireNickname(nickname);
        if (!playersReady.containsKey(normalizedNickname)) {
            throw new IllegalArgumentException("Player not in room: " + normalizedNickname);
        }
        playersReady.put(normalizedNickname, ready);
    }

    /**
     * Transitions the room from {@code OPEN} to
     * {@link it.polimi.ingsw.shared.lobby.RoomState#IN_GAME}. Called by
     * {@code LobbyServiceImpl.launchGame} after the
     * {@code GameStateController} has been built and stored — see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8 step 3 for why the
     * ordering (store controller, then mark in-game) matters.
     *
     * @throws IllegalStateException if the room is already
     *         {@link it.polimi.ingsw.shared.lobby.RoomState#CLOSED}
     */
    public synchronized void setInGame() {
        if (state == RoomState.CLOSED) {
            throw new IllegalStateException("Room is already closed");
        }
        state = RoomState.IN_GAME;
    }

    /**
     * Transitions the room to
     * {@link it.polimi.ingsw.shared.lobby.RoomState#CLOSED}. Idempotent —
     * calling this on an already-closed room simply re-sets the same state.
     * Does not remove the room from {@link ServerRoomDirectory}; that is
     * {@link ServerRoomDirectory#closeRoom}'s responsibility (which calls
     * this as part of its own teardown).
     */
    public synchronized void setClosed() {
        state = RoomState.CLOSED;
    }

    /** @return {@code true} if the room is in {@code OPEN} state (joinable from the lobby) */
    public synchronized boolean isOpen() {
        return state == RoomState.OPEN;
    }

    /** @return {@code true} if the room is in {@code IN_GAME} state (has an active controller) */
    public synchronized boolean isInGame() {
        return state == RoomState.IN_GAME;
    }

    /**
     * @return a snapshot copy of the room's current member nicknames, in
     *         join order (host first, unless host re-promotion has
     *         occurred). Mutating the returned list does not affect this
     *         room.
     */
    public synchronized List<String> getPlayers() {
        return new ArrayList<>(playersReady.keySet());
    }

    /**
     * Builds an immutable, point-in-time {@link RoomSummaryView} of this
     * room's id, host, target/current player counts, minimum-to-start
     * threshold, state, and per-player (nickname, isHost, ready) tuples —
     * the DTO sent to clients on {@code ROOM_CREATED}/{@code ROOM_UPDATED}/etc.
     */
    public synchronized RoomSummaryView toSummaryView() {
        List<RoomPlayerView> players = new ArrayList<>();
        for (Map.Entry<String, Boolean> entry : playersReady.entrySet()) {
            players.add(new RoomPlayerView(
                    entry.getKey(),
                    Objects.equals(entry.getKey(), ownerNickname),
                    entry.getValue()
            ));
        }
        return new RoomSummaryView(
                roomId,
                ownerNickname,
                targetPlayers,
                playersReady.size(),
                minimumPlayersToStart,
                state,
                players
        );
    }

    /** Delegates to {@link IdentityNormalizer#normalizeNickname(String)}. */
    private static String requireNickname(String nickname) {
        return IdentityNormalizer.normalizeNickname(nickname);
    }
}
