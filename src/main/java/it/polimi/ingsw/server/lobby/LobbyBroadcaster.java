package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.protocol.*;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.HashMap;

/**
 * Server-side {@link LobbyView}: pushes events through the
 * {@link ServerConnectionRegistry}. Each event reaches the target room and
 * the global lobby only — never clients sitting in other rooms.
 */
public class LobbyBroadcaster implements LobbyView {

    private final ServerConnectionRegistry registry;

    public LobbyBroadcaster(ServerConnectionRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry cannot be null");
    }

    @Override
    public void notifyRoomCreated(RoomSummaryView room) {
        broadcastToLobbyAndRoom(room.roomId(), "ROOM_CREATED", Map.of("room", room));
    }

    @Override
    public void notifyRoomUpdated(RoomSummaryView room) {
        broadcastToLobbyAndRoom(room.roomId(), "ROOM_UPDATED", Map.of("room", room));
    }

    @Override
    public void notifyRoomClosed(RoomId roomId) {
        broadcastToLobbyAndRoom(roomId, "ROOM_CLOSED", Map.of("roomId", roomId.value()));
        // Release the (now dead) room's connections back to the lobby.
        registry.unbindAllFromRoom(roomId);
    }

    @Override
    public void notifyRoomStarted(RoomId roomId) {
        broadcastToLobbyAndRoom(roomId, "ROOM_STARTED", Map.of("roomId", roomId.value()));
    }

    @Override
    public void notifyConnectionReady(String nickname, RoomId zombieRoomId, boolean previousMatchEnded) {
        Map<String, Object> payload = new HashMap<>();
        if (zombieRoomId != null) payload.put("zombieRoomId", zombieRoomId.value());
        if (previousMatchEnded) payload.put("matchEnded", true);
        unicast(nickname, "CONNECTION_READY", payload);
    }

    @Override
    public void notifyRoomList(String recipientNickname, List<RoomSummaryView> rooms) {
        unicast(recipientNickname, "ROOM_LIST", Map.of("rooms", rooms));
    }

    @Override
    public void notifyRoomJoined(String nickname, RoomId roomId) {
        broadcastToLobbyAndRoom(roomId, "ROOM_JOINED",
                Map.of("nickname", nickname, "roomId", roomId.value()));
    }

    @Override
    public void notifyRoomLeft(String nickname, RoomId roomId) {
        broadcastToLobbyAndRoom(roomId, "ROOM_LEFT",
                Map.of("nickname", nickname, "roomId", roomId.value()));
    }

    @Override
    public void notifyRoomReadyChanged(String nickname, RoomId roomId, boolean ready) {
        broadcastToLobbyAndRoom(roomId, "ROOM_READY_CHANGED",
                Map.of("nickname", nickname, "roomId", roomId.value(), "ready", ready));
    }

    @Override
    public void notifyLobbyError(String recipientNickname, String message) {
        // No recipient = server-side failure logged elsewhere; never broadcast.
        if (recipientNickname != null) {
            unicast(recipientNickname, "LOBBY_ERROR", Map.of("message", message));
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private void unicast(String nickname, String type, Map<String, Object> payload) {
        if (nickname == null) return;
        // A nickname may have several connections (multi-device); push to all.
        for (ConnectionId id : registry.getConnectionIds(nickname)) {
            registry.getSink(id).ifPresent(s ->
                    s.pushEvent(new NetworkEvent(type, nickname, null, payload)));
        }
    }

    /** Pushes to lobby clients and to members of the room; others are skipped. */
    private void broadcastToLobbyAndRoom(RoomId roomId, String type, Map<String, Object> payload) {
        for (ClientEventSink sink : registry.getLobbyAndRoomSinks(roomId)) {
            sink.pushEvent(new NetworkEvent(type, null, null, payload));
        }
    }
}
