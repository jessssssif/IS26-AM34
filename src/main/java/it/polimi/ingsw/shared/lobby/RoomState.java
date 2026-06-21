package it.polimi.ingsw.shared.lobby;

/**
 * Lifecycle state of a game room, carried by
 * {@link RoomSummaryView#state()}.
 *
 * <p>Transitions are one-way and server-driven:
 * {@code OPEN} &rarr; {@code IN_GAME} happens when the host calls
 * {@code START_ROOM} ({@link LobbyController#startRoom}); {@code IN_GAME} (or
 * {@code OPEN}) &rarr; {@code CLOSED} happens when the room is torn down
 * (e.g. the last player leaves, or the match ends and {@code closeRoom}
 * runs, triggering {@link LobbyView#notifyRoomClosed}).
 */
public enum RoomState {
    /** Joinable: visible in {@link LobbyController#listOpenRooms()}, accepts {@code JOIN_ROOM}. */
    OPEN,
    /** The match has started; no longer joinable via the normal lobby flow. */
    IN_GAME,
    /** Torn down; no longer tracked by the server. */
    CLOSED
}
