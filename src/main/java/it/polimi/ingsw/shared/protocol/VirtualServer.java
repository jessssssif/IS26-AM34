package it.polimi.ingsw.shared.protocol;

import it.polimi.ingsw.game.model.enums.Color;

/**
 * Transport-agnostic client→server contract. Groups every lobby and
 * match request. TCP and RMI implementations differ only in how the
 * call travels; the methods are identical.
 *
 * @see it.polimi.ingsw.client.middleware.VirtualServerImpl
 * @see it.polimi.ingsw.shared.protocol.ClientEventSink
 * @see it.polimi.ingsw.shared.protocol.Action
 */
public interface VirtualServer {

    // ── Connection lifecycle ──────────────────────────────────────────────

    /**
     * Opens the transport and registers the nickname with the server.
     * @return {@code true} if the server accepted the nickname,
     *         {@code false} if it was already in use
     */
    boolean connect(String host, int port, String nickname);

    /**
     * Closes the underlying transport.
     */
    void disconnect();

    /**
     * Registers the sink for server-pushed events (typically the
     * {@code ClientEventRouter}). Must be called before
     * {@link #connect(String, int, String)}; latched once.
     */
    void setEventSink(ClientEventSink eventSink);

    // ── Lobby surface ─────────────────────────────────────────────────────

    /**
     * Asks the server to create a room. The real {@link RoomId} arrives
     * asynchronously via a {@code ROOM_CREATED} event.
     */
    void createRoom(int targetPlayers);

    /**
     * Joins an existing room.
     */
    void joinRoom(RoomId roomId);

    /**
     * Leaves the room. If this was the last player, the server closes the room.
     */
    void leaveRoom(RoomId roomId);

    /**
     * Toggles the ready flag for the connected player in the given room.
     */
    void markReady(RoomId roomId, boolean ready);

    /**
     * Hosts only: starts the room (transition to in-game).
     */
    void startRoom(RoomId roomId);

    /**
     * Attempts to reconnect to an ongoing match.
     */
    void reconnect(RoomId roomId);

    /**
     * Asks the server for the list of currently open rooms. Reply arrives via
     * {@code ROOM_LIST}.
     */
    void listOpenRooms();

    // ── Match surface ─────────────────────────────────────────────────────

    /**
     * Submits the player's colour choice during the GameStart phase.
     */
    void chooseColor(RoomId roomId, Color color);

    /**
     * Places the player's totem on the offer trace at {@code tileIndex}.
     */
    void placeTotem(RoomId roomId, int tileIndex);

    /**
     * Picks a card from the dashboard. {@code fromUpperRow} selects the row;
     * {@code position} is the 1-based index of the card in that row as
     * displayed to the player.
     */
    void pickCard(RoomId roomId, boolean fromUpperRow, int position);

    /**
     * Picks an extra card granted by an Inventor effect. Always from the
     * upper row. {@code position} is the 1-based index.
     */
    void pickExtraCard(RoomId roomId, int position);

    /**
     * Ends the current player's turn.
     */
    void endTurn(RoomId roomId);

    /**
     * Skips an optional extra turn.
     */
    void skipExtraTurn(RoomId roomId);

    /** Sends the player's "Next Round" acknowledgement after the
     *  round-end resolution overlay. The server only advances the
     *  round once every connected player has sent this. */
    void sendNextRoundAck(RoomId roomId);
}
