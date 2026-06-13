package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.List;

/**
 * Server-to-client lobby notification contract.
 *
 * <p>One method per lobby event: each method here corresponds to exactly
 * one {@code eventType} on the wire
 * ({@link it.polimi.ingsw.shared.protocol.NetworkEvent}), matching the
 * event constant in
 * {@link it.polimi.ingsw.client.transport.ClientEventRouter}'s dispatch
 * switch (e.g. {@code notifyRoomCreated} &harr; {@code "ROOM_CREATED"}).
 * Implemented on the server by {@code LobbyBroadcaster}, which
 * turns each call into a {@link it.polimi.ingsw.shared.protocol.NetworkEvent}
 * addressed to one player, or broadcast to the lobby/room. On the client
 * side, {@code ClientLobbyEventApplier} implements this interface and
 * updates {@code ClientLobbyModel}. See
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;4.2 and &sect;8.
 */
public interface LobbyView {

    /**
     * Unicasts {@code "ROOM_LIST"}: reply to a {@code LIST_OPEN_ROOMS}
     * request, listing every currently open room.
     *
     * @param recipientNickname the player who asked for the list
     * @param rooms              one summary per open room
     */
    void notifyRoomList(String recipientNickname, List<RoomSummaryView> rooms);

    /**
     * Broadcasts {@code "ROOM_CREATED"}: a new room was created (reply to
     * {@code CREATE_ROOM}). Carries the full room snapshot, including the
     * server-generated {@link it.polimi.ingsw.shared.protocol.RoomId}.
     *
     * @param room snapshot of the newly created room
     */
    void notifyRoomCreated(RoomSummaryView room);

    /**
     * Broadcasts {@code "ROOM_UPDATED"} to a room's members: the room's
     * membership, ready flags, or state changed (join/leave/ready toggle).
     *
     * @param room the room's updated snapshot
     */
    void notifyRoomUpdated(RoomSummaryView room);

    /**
     * Broadcasts {@code "ROOM_CLOSED"}: the room was closed (e.g. the last
     * player left, or the match ended and {@code closeRoom} ran). Clients
     * should remove the room from any open-room listing.
     *
     * @param roomId the closed room's id
     */
    void notifyRoomClosed(RoomId roomId);

    /**
     * Unicasts {@code "ROOM_JOINED"}: confirms to {@code nickname} that
     * their {@code JOIN_ROOM} request for {@code roomId} succeeded.
     *
     * @param nickname the player who joined
     * @param roomId   the room they joined
     */
    void notifyRoomJoined(String nickname, RoomId roomId);

    /**
     * Broadcasts {@code "ROOM_LEFT"} to the room's remaining members:
     * {@code nickname} left {@code roomId} (voluntarily via
     * {@code LEAVE_ROOM}, or as part of disconnect handling — see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1).
     *
     * @param nickname the player who left
     * @param roomId   the room they left
     */
    void notifyRoomLeft(String nickname, RoomId roomId);

    /**
     * Broadcasts {@code "ROOM_READY_CHANGED"} to a room's members:
     * {@code nickname}'s ready flag in {@code roomId} changed to
     * {@code ready} (reply to {@code MARK_READY}).
     *
     * @param nickname the player whose ready flag changed
     * @param roomId   the room they are in
     * @param ready    the new ready state
     */
    void notifyRoomReadyChanged(String nickname, RoomId roomId, boolean ready);

    /**
     * Broadcasts {@code "ROOM_STARTED"}: the room transitioned from lobby
     * to in-game (reply to the host's {@code START_ROOM}). Clients
     * transition from the lobby view to the match view.
     *
     * @param roomId the room that started
     */
    void notifyRoomStarted(RoomId roomId);

    /**
     * Unicasts {@code "CONNECTION_READY"}: sent once a freshly registered
     * connection is ready to use, as part of the FA4 resilience flow (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1). If the player has a
     * stale ("zombie") room from a previous session, {@code zombieRoomId}
     * identifies it so the client can offer to reconnect;
     * {@code previousMatchEnded} tells the client whether that previous
     * match has already concluded (in which case reconnecting is moot).
     *
     * @param nickname            the newly registered player
     * @param zombieRoomId        a stale room from a previous session, or
     *                            {@code null} if none
     * @param previousMatchEnded  {@code true} if the match in
     *                            {@code zombieRoomId} has already ended
     */
    void notifyConnectionReady(String nickname, RoomId zombieRoomId, boolean previousMatchEnded);

    /**
     * Unicasts {@code "LOBBY_ERROR"}: a lobby-level request was rejected
     * (e.g. an illegal {@code CREATE_ROOM}/{@code JOIN_ROOM}/{@code START_ROOM}).
     * Unlike {@code VirtualView.showError}, the underlying broadcaster's
     * {@code unicast} for lobby errors pushes to <em>every</em> connection
     * sharing {@code recipientNickname}, so all of the user's devices see
     * the error (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.2).
     *
     * @param recipientNickname the player to notify
     * @param message            human-readable error description
     */
    void notifyLobbyError(String recipientNickname, String message);
}
