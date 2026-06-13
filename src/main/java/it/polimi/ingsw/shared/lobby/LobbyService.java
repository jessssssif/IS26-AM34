package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.List;

/**
 * Server-side lobby and room lifecycle contract: client&rarr;server
 * room-lifecycle requests (create/join/leave/ready/start/reconnect/list).
 *
 * <p>Implemented by {@code LobbyServiceImpl}, which {@code ServerRequestRouter}
 * dispatches LOBBY-scoped {@link it.polimi.ingsw.shared.protocol.Action}s
 * to. Replies and lobby-wide notifications travel back via the
 * {@link LobbyView} interface, implemented by
 * {@code LobbyBroadcaster}. See
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8 for the full match lifecycle.
 */
public interface LobbyService {

    /**
     * Creates a new room owned by {@code request.ownerNickname()} with
     * {@code request.targetPlayers()} seats. The caller is automatically
     * the first (host) member of the new room.
     *
     * @param request the creation parameters
     * @return the newly generated room id
     */
    RoomId createRoom(CreateRoomRequest request);

    /**
     * Tries to add the requesting player to the target room.
     *
     * @return {@code true} when the player was actually added to the room,
     *         {@code false} when the request was rejected (room not found/full,
     *         duplicate player, room already started, ...).
     */
    boolean joinRoom(JoinRoomRequest request);

    /**
     * Tries to remove the requesting player from the target room.
     *
     * <p>If the leaving player was the host and other players remain, the
     * next player in the room is promoted to host automatically — no
     * client request needed (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1). The room's
     * {@code targetPlayers} is left unchanged: by design the room does not
     * shrink itself when somebody drops out.
     *
     * @param nickname the leaving player's (normalised) nickname
     * @param roomId   the room to leave
     * @return {@code true} when the player was actually removed,
     *         {@code false} when no state change happened.
     */
    boolean leaveRoom(String nickname, RoomId roomId);

    /**
     * Toggles whether {@code nickname} is ready to start the match in
     * {@code roomId}. Triggers a {@code "ROOM_READY_CHANGED"} notification
     * to every member of the room.
     *
     * @param nickname the player whose ready flag changes
     * @param roomId   the room the player is in
     * @param ready    the new ready state
     */
    void markReady(String nickname, RoomId roomId, boolean ready);

    /**
     * Host-only: starts the room, transitioning it from lobby to in-game.
     * The transition is performed atomically on the room's monitor (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;7.3): it instantiates the
     * preparation and game-state controllers, wires them to a
     * {@code GameEventAccumulator}, and stores the controller in the room
     * directory before notifying the room with {@code "ROOM_STARTED"}.
     *
     * @param nickname the requesting player's (normalised) nickname; must be the host
     * @param roomId   the room to start
     */
    void startRoom(String nickname, RoomId roomId);

    /**
     * Attempts to reconnect {@code nickname} to an in-progress match in
     * {@code roomId} after a connection loss (FA4 resilience flow, see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1).
     *
     * @param nickname the reconnecting player's (normalised) nickname
     * @param roomId   the room of the suspended/ongoing match
     * @return {@code true} if the reconnection succeeded and the player
     *         rejoined the match, {@code false} otherwise
     */
    boolean reconnect(String nickname, RoomId roomId);

    /**
     * Lists every room currently in {@link RoomState#OPEN} state, i.e.
     * joinable rooms that have not yet started. Used to answer
     * {@code LIST_OPEN_ROOMS} with a {@code "ROOM_LIST"} event.
     *
     * @return one summary per open room, in no particular order
     */
    List<RoomSummaryView> listOpenRooms();
}
