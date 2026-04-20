package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.server.network.GameRoomContext;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.JoinRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.server.network.ServerRoomDirectory;

import java.util.List;
import java.util.Objects;

/**
 * Skeleton lobby-service implementation backed by {@link ServerRoomDirectory}.
 */
public class LobbyServiceImpl implements LobbyService {

    private static final int MIN_PLAYERS_TO_START = 2;
    private static final int MIN_TARGET_PLAYERS = 2;
    private static final int MAX_TARGET_PLAYERS = 5;

    private final ServerRoomDirectory roomDirectory;
    private final LobbyView lobbyView;

    public LobbyServiceImpl(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView
    ) {
        this.roomDirectory = Objects.requireNonNull(roomDirectory, "roomDirectory cannot be null");
        this.lobbyView = Objects.requireNonNull(lobbyView, "lobbyView cannot be null");
    }

    @Override
    public RoomId createRoom(CreateRoomRequest request) {
        Objects.requireNonNull(request, "request cannot be null");
        validateTargetPlayers(request.targetPlayers());

        GameRoomContext room = roomDirectory.openRoom(
                request.ownerNickname(),
                request.targetPlayers(),
                MIN_PLAYERS_TO_START
        );
        lobbyView.notifyRoomCreated(room.toSummaryView());
        return room.getRoomId();
    }

    @Override
    public void joinRoom(JoinRoomRequest request) {
        Objects.requireNonNull(request, "request cannot be null");
        GameRoomContext room = findRoomOrNotify(request.roomId(), request.nickname());
        if (room == null) {
            return;
        }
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
        if (room == null) {
            return;
        }
        List<String> playersBefore = room.getPlayers();
        room.detachPlayer(nickname);

        if (!playersBefore.contains(nickname)) {
            lobbyView.notifyLobbyError(nickname, "Player is not in room " + roomId.value());
            return;
        }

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
        if (room == null) {
            return;
        }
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
        if (room == null) {
            return;
        }
        if (!room.getOwnerNickname().equals(nickname)) {
            lobbyView.notifyLobbyError(nickname, "Only host can start the room");
            return;
        }
        if (!room.canHostStartNow()) {
            lobbyView.notifyLobbyError(nickname, "Not enough ready players to start");
            return;
        }
        room.setInGame();
        lobbyView.notifyRoomStarted(roomId);
        lobbyView.notifyRoomUpdated(room.toSummaryView());
    }

    @Override
    public List<RoomSummaryView> listOpenRooms() {
        return roomDirectory.getOpenRooms().stream()
                .map(GameRoomContext::toSummaryView)
                .toList();
    }

    private static void validateTargetPlayers(int targetPlayers) {
        if (targetPlayers < MIN_TARGET_PLAYERS || targetPlayers > MAX_TARGET_PLAYERS) {
            throw new IllegalArgumentException(
                    "targetPlayers must be in [" + MIN_TARGET_PLAYERS + ", " + MAX_TARGET_PLAYERS + "]"
            );
        }
    }

    private GameRoomContext findRoomOrNotify(RoomId roomId, String recipientNickname) {
        Objects.requireNonNull(roomId, "roomId cannot be null");
        GameRoomContext room = roomDirectory.getRoom(roomId).orElse(null);
        if (room == null) {
            lobbyView.notifyLobbyError(recipientNickname, "Room not found: " + roomId.value());
        }
        return room;
    }
}
