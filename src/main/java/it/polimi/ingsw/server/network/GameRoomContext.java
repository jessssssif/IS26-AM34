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
 * Runtime container for one room/match.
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

    public synchronized boolean canHostStartNow() {
        if (!isOpen()) {
            return false;
        }
        if (playersReady.size() < minimumPlayersToStart) {
            return false;
        }
        // Every player currently in the room must have flipped ready=true.
        // Previously this checked readyCount >= minimumPlayersToStart, which
        // let the host start a 5-player room as soon as 2 of 5 players were
        // ready — counterintuitive and asymmetric with the "Not enough ready
        // players to start" error users saw at smaller counts.
        long readyCount = playersReady.values().stream().filter(Boolean::booleanValue).count();
        return readyCount == playersReady.size();
    }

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

    public synchronized void setPlayerReady(String nickname, boolean ready) {
        String normalizedNickname = requireNickname(nickname);
        if (!playersReady.containsKey(normalizedNickname)) {
            throw new IllegalArgumentException("Player not in room: " + normalizedNickname);
        }
        playersReady.put(normalizedNickname, ready);
    }

    public synchronized void setInGame() {
        if (state == RoomState.CLOSED) {
            throw new IllegalStateException("Room is already closed");
        }
        state = RoomState.IN_GAME;
    }

    public synchronized void setClosed() {
        state = RoomState.CLOSED;
    }

    public synchronized boolean isOpen() {
        return state == RoomState.OPEN;
    }

    public synchronized boolean isInGame() {
        return state == RoomState.IN_GAME;
    }

    public synchronized List<String> getPlayers() {
        return new ArrayList<>(playersReady.keySet());
    }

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
