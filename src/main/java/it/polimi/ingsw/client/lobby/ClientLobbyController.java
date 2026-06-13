package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;

/**
 * Client-side lobby command contract: the UI-agnostic surface shared by the
 * CLI and GUI front ends (see {@code client.lobby} package Javadoc). Every
 * method forwards to the server through {@code ServerProxy}; the resulting
 * state changes arrive asynchronously as {@code NetworkEvent}s and are
 * applied to {@link ClientLobbyModel} by {@link ClientLobbyEventApplier}, not
 * by the return value of these methods (with the single exception of
 * {@link #createRoom}, which always returns {@code null} — see below).
 */
public interface ClientLobbyController {

    /**
     * Asks the server to create a new room for {@code targetPlayers}
     * players. The real {@link RoomId} is not known synchronously: it
     * arrives later via a {@code ROOM_CREATED} event and is applied to
     * {@link ClientLobbyModel} by {@link ClientLobbyEventApplier}.
     *
     * @param targetPlayers desired room size (2-5)
     * @return always {@code null}; the assigned {@link RoomId} must be read
     *         from {@link ClientLobbyModel#getCurrentRoom()} after the
     *         {@code ROOM_CREATED} event is applied
     */
    RoomId createRoom(int targetPlayers);

    /** Asks the server to join {@code roomId}. */
    void joinRoom(RoomId roomId);

    /** Asks the server to leave {@code roomId}. If this was the last player, the server closes the room. */
    void leaveRoom(RoomId roomId);

    /** Toggles this player's ready flag in {@code roomId}. */
    void setReady(RoomId roomId, boolean ready);

    /** Host-only: asks the server to start the match in {@code roomId} (lobby &rarr; in-game transition). */
    void startRoom(RoomId roomId);

    /**
     * Attempts to reconnect to an ongoing match in {@code roomId} (FA4
     * resilience flow, see {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1).
     */
    void reconnect(RoomId roomId);

    /** Asks the server for the current list of open rooms; reply arrives via a {@code ROOM_LIST} event. */
    void refreshOpenRooms();
}
