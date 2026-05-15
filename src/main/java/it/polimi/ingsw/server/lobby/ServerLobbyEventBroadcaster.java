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
 * {@link LobbyView} that pushes events via
 * {@link ServerConnectionRegistry}. Lobby events are scoped to the
 * relevant room plus clients in the global lobby — clients sitting
 * in <em>other</em> rooms (e.g. mid-match) must not see chatter
 * from rooms they are not in.
 */
public class ServerLobbyEventBroadcaster implements LobbyView {

    private final ServerConnectionRegistry registry;

    public ServerLobbyEventBroadcaster(ServerConnectionRegistry registry) {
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
    }

    @Override
    public void notifyRoomStarted(RoomId roomId) {
        broadcastToLobbyAndRoom(roomId, "ROOM_STARTED", Map.of("roomId", roomId.value()));
    }

    @Override
    public void notifyConnectionReady(String nickname, RoomId zombieRoomId) {
        Map<String, Object> payload = new HashMap<>();
        if (zombieRoomId != null) payload.put("zombieRoomId", zombieRoomId.value());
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
        if (recipientNickname != null) {
            unicast(recipientNickname, "LOBBY_ERROR", Map.of("message", message));
        }
        // Server-side failures with no recipient are logged upstream;
        // never broadcast errors globally — they would leak into other rooms.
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

    /**
     * Pushes the event to clients in the global lobby and to members
     * of the given room. Clients bound to other rooms are skipped.
     */
    private void broadcastToLobbyAndRoom(RoomId roomId, String type, Map<String, Object> payload) {
        for (ClientEventSink sink : registry.getLobbyAndRoomSinks(roomId)) {
            sink.pushEvent(new NetworkEvent(type, null, null, payload));
        }
    }
}
