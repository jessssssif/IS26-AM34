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
 * {@link LobbyView} that pushes lobby events to clients via the
 * {@link ServerConnectionRegistry}.
 * Broadcast events (room created, updated, closed, started) are sent to every
 * connected client.  Unicast events (lobby errors, room list) are sent only to
 * the named recipient.  A {@code null} recipient in
 * {@link #notifyLobbyError} triggers a broadcast (used for server-side
 * failures where no single player is to blame).
 */
public class LobbyEventBroadcaster implements LobbyView {

    private final ServerConnectionRegistry registry;

    public LobbyEventBroadcaster(ServerConnectionRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry cannot be null");
    }

    @Override public void notifyRoomCreated(RoomSummaryView room) { broadcast("ROOM_CREATED", Map.of("room", room)); }
    @Override public void notifyRoomUpdated(RoomSummaryView room) { broadcast("ROOM_UPDATED", Map.of("room", room)); }
    @Override public void notifyRoomClosed(RoomId roomId) { broadcast("ROOM_CLOSED", Map.of("roomId", roomId.value())); }
    @Override public void notifyRoomStarted(RoomId roomId) { broadcast("ROOM_STARTED", Map.of("roomId", roomId.value())); }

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
        broadcast("ROOM_JOINED", Map.of("nickname", nickname, "roomId", roomId.value()));
    }

    @Override
    public void notifyRoomLeft(String nickname, RoomId roomId) {
        broadcast("ROOM_LEFT", Map.of("nickname", nickname, "roomId", roomId.value()));
    }

    @Override
    public void notifyRoomReadyChanged(String nickname, RoomId roomId, boolean ready) {
        broadcast("ROOM_READY_CHANGED",
                Map.of("nickname", nickname, "roomId", roomId.value(), "ready", ready));
    }

    @Override
    public void notifyLobbyError(String recipientNickname, String message) {
        if (recipientNickname == null) {
            broadcast("LOBBY_ERROR", Map.of("message", message));
        } else {
            unicast(recipientNickname, "LOBBY_ERROR", Map.of("message", message));
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private void unicast(String nickname, String type, Map<String, Object> payload) {
        if (nickname == null) return;
        // Lobby-level events (errors, invitations, etc.) target the user as
        // a whole. With the multi-valued registry the same nickname may map
        // to several connections (different devices/rooms), so we push to
        // all of them — every device the user is logged in with should see
        // the lobby error.
        for (ConnectionId id : registry.getConnectionIds(nickname)) {
            registry.getSink(id).ifPresent(s ->
                    s.pushEvent(new NetworkEvent(type, nickname, null, payload)));
        }
    }

    private void broadcast(String type, Map<String, Object> payload) {
        for (ClientEventSink sink : registry.getAllSinks()) {
            sink.pushEvent(new NetworkEvent(type, null, null, payload));
        }
    }
}
