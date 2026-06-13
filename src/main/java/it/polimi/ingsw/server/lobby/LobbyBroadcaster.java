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

    /**
     * @param registry connection registry used to resolve recipient sinks;
     *                  must not be {@code null}
     * @throws NullPointerException if {@code registry} is {@code null}
     */
    public LobbyBroadcaster(ServerConnectionRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry cannot be null");
    }

    /**
     * Notifies the lobby and the room's members that a new room was
     * created, sending a {@code ROOM_CREATED} event carrying the
     * {@link RoomSummaryView}.
     */
    @Override
    public void notifyRoomCreated(RoomSummaryView room) {
        broadcastToLobbyAndRoom(room.roomId(), "ROOM_CREATED", Map.of("room", room));
    }

    /**
     * Notifies the lobby and the room's members of a change to the room's
     * summary (e.g. player count, ready states), sending a
     * {@code ROOM_UPDATED} event carrying the updated {@link RoomSummaryView}.
     */
    @Override
    public void notifyRoomUpdated(RoomSummaryView room) {
        broadcastToLobbyAndRoom(room.roomId(), "ROOM_UPDATED", Map.of("room", room));
    }

    /**
     * Notifies the lobby and the room's members that the room no longer
     * exists, sending a {@code ROOM_CLOSED} event, and releases the
     * room's connections back to the lobby via
     * {@link ServerConnectionRegistry#unbindAllFromRoom}. Called after the
     * room has been removed from the directory — any connection still
     * bound to it must be un-bound so it can join/create new rooms.
     */
    @Override
    public void notifyRoomClosed(RoomId roomId) {
        broadcastToLobbyAndRoom(roomId, "ROOM_CLOSED", Map.of("roomId", roomId.value()));
        // Release the (now dead) room's connections back to the lobby.
        registry.unbindAllFromRoom(roomId);
    }

    /**
     * Notifies the lobby and the room's members that the room has
     * transitioned from lobby to in-game, sending a {@code ROOM_STARTED}
     * event.
     */
    @Override
    public void notifyRoomStarted(RoomId roomId) {
        broadcastToLobbyAndRoom(roomId, "ROOM_STARTED", Map.of("roomId", roomId.value()));
    }

    /**
     * Unicasts a {@code CONNECTION_READY} event to every connection
     * registered under {@code nickname}, signalling that the server has
     * finished post-connect bookkeeping for this client.
     *
     * @param nickname           recipient; if {@code null} this is a no-op
     * @param zombieRoomId       if non-{@code null}, the id of a stale room
     *                           this nickname was still bound to (included
     *                           in the payload as {@code "zombieRoomId"} so
     *                           the client can decide whether to attempt a
     *                           reconnect into it)
     * @param previousMatchEnded whether the player's previous match (if
     *                           any, identified by {@code zombieRoomId|})
     *                           has already ended; sent as
     *                           {@code "matchEnded"}
     */
    @Override
    public void notifyConnectionReady(String nickname, RoomId zombieRoomId, boolean previousMatchEnded) {
        Map<String, Object> payload = new HashMap<>();
        if (zombieRoomId != null) payload.put("zombieRoomId", zombieRoomId.value());
        payload.put("matchEnded", previousMatchEnded);
        unicast(nickname, "CONNECTION_READY", payload);
    }

    /**
     * Unicasts the current list of open (joinable) rooms to one connection
     * as a {@code ROOM_LIST} event, in response to a
     * {@code LIST_OPEN_ROOMS} request.
     */
    @Override
    public void notifyRoomList(String recipientNickname, List<RoomSummaryView> rooms) {
        unicast(recipientNickname, "ROOM_LIST", Map.of("rooms", rooms));
    }

    /**
     * Notifies the lobby and the room's members that {@code nickname}
     * joined {@code roomId}, sending a {@code ROOM_JOINED} event.
     */
    @Override
    public void notifyRoomJoined(String nickname, RoomId roomId) {
        broadcastToLobbyAndRoom(roomId, "ROOM_JOINED",
                Map.of("nickname", nickname, "roomId", roomId.value()));
    }

    /**
     * Notifies the lobby and the room's members that {@code nickname} left
     * {@code roomId}, sending a {@code ROOM_LEFT} event. The recipient set
     * is computed from the room's <em>current</em> membership, i.e. after
     * the departure has already been applied to the room state.
     */
    @Override
    public void notifyRoomLeft(String nickname, RoomId roomId) {
        broadcastToLobbyAndRoom(roomId, "ROOM_LEFT",
                Map.of("nickname", nickname, "roomId", roomId.value()));
    }

    /**
     * Notifies the lobby and the room's members that {@code nickname}
     * toggled their ready flag, sending a {@code ROOM_READY_CHANGED} event
     * carrying the new {@code ready} state.
     */
    @Override
    public void notifyRoomReadyChanged(String nickname, RoomId roomId, boolean ready) {
        broadcastToLobbyAndRoom(roomId, "ROOM_READY_CHANGED",
                Map.of("nickname", nickname, "roomId", roomId.value(), "ready", ready));
    }

    /**
     * Unicasts a {@code LOBBY_ERROR} event to {@code recipientNickname}
     * carrying {@code message}.
     *
     * @param recipientNickname target connection's nickname, or
     *                           {@code null} if the failure is purely
     *                           server-side (logged elsewhere) and has no
     *                           client to notify — in that case this is a
     *                           no-op and the error is never broadcast
     * @param message           human-readable error text
     */
    @Override
    public void notifyLobbyError(String recipientNickname, String message) {
        // No recipient = server-side failure logged elsewhere; never broadcast.
        if (recipientNickname != null) {
            unicast(recipientNickname, "LOBBY_ERROR", Map.of("message", message));
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    /**
     * Pushes a {@link NetworkEvent} of type {@code type} to every connection
     * currently registered under {@code nickname}.
     *
     * <p>A nickname is not globally unique (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.2): the same display name
     * may be logged in from several devices simultaneously, and a
     * lobby-level notification like "you cannot create this room" is meant
     * to reach all of them — hence the loop over
     * {@link ServerConnectionRegistry#getConnectionIds}.
     *
     * @param nickname recipient nickname; if {@code null}, this is a no-op
     * @param type     {@code NetworkEvent} type/verb
     * @param payload  event payload
     */
    private void unicast(String nickname, String type, Map<String, Object> payload) {
        if (nickname == null) return;
        // A nickname may have several connections (multi-device); push to all.
        for (ConnectionId id : registry.getConnectionIds(nickname)) {
            registry.getSink(id).ifPresent(s ->
                    s.pushEvent(new NetworkEvent(type, nickname, null, payload)));
        }
    }

    /**
     * Pushes a {@link NetworkEvent} of type {@code type} to every sink
     * returned by {@link ServerConnectionRegistry#getLobbyAndRoomSinks} —
     * i.e. clients currently in the global lobby plus members of
     * {@code roomId}. Clients sitting in unrelated rooms never receive
     * this event.
     */
    private void broadcastToLobbyAndRoom(RoomId roomId, String type, Map<String, Object> payload) {
        for (ClientEventSink sink : registry.getLobbyAndRoomSinks(roomId)) {
            sink.pushEvent(new NetworkEvent(type, null, null, payload));
        }
    }
}
