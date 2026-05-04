package it.polimi.ingsw.shared.middleware;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

/**
 * Transport-agnostic <em>client → server</em> middleware contract.
 *
 * <p>This interface is the single entry point a client uses to interact with
 * the server-side model. It groups every request the client can issue, both
 * lobby-scoped (room lifecycle) and match-scoped (in-game actions). The two
 * concrete implementations
 * ({@link it.polimi.ingsw.client.middleware.TcpServerProxy TcpServerProxy} and
 * {@link it.polimi.ingsw.client.middleware.RmiServerProxy RmiServerProxy})
 * differ only in <strong>how</strong> the call travels across the wire — the
 * <strong>methods called</strong> by the upper layers (CLI, GUI, controllers)
 * are exactly the same.
 *
 * <h3>Why a proxy and not raw {@code NetworkRequest}?</h3>
 * Higher layers used to build {@code NetworkRequest} envelopes inline and pass
 * them to the {@code ClientTransport}; this leaked the wire format into
 * the controllers and forced every payload key to be re-typed at every call
 * site. The proxy hides that envelope construction in one place per transport
 * and removes any chance of a payload field being duplicated with envelope
 * fields (e.g. {@code roomId} or {@code nickname}).
 */
public interface ServerProxy {

    // ── Connection lifecycle ──────────────────────────────────────────────

    /**
     * Opens the underlying transport and binds the local nickname.
     */
    void connect(String host, int port, String nickname);

    /**
     * Closes the underlying transport.
     */
    void disconnect();

    /**
     * Returns the transport actually used by this proxy. Useful for diagnostics
     * and for room creation, which records which transport the room owner is
     * using.
     */
    TransportType getTransportType();

    /**
     * Registers the sink that will receive every server-pushed
     * {@link it.polimi.ingsw.shared.protocol.NetworkEvent NetworkEvent}
     * — typically the {@code ClientEventRouter}. Must be called before
     * {@link #connect(String, int, String)}; the underlying transport
     * latches the sink and never changes it afterward.
     *
     * <p>Having this method on the {@code ServerProxy} interface (and not
     * just on the concrete TCP/RMI subclasses) means GUI/CLI bootstrap
     * code can wire the sink without {@code instanceof} branching.
     */
    void setEventSink(ClientEventSink eventSink);

    // ── Lobby surface ─────────────────────────────────────────────────────

    /**
     * Asks the server to create a new room with {@code targetPlayers} seats.
     * The owner is the connected nickname; the real {@link RoomId} arrives
     * asynchronously through a {@code ROOM_CREATED} event.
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
     * Picks a card from the dashboard. {@code fromUpperRow} selects the row.
     */
    void pickCard(RoomId roomId, String cardName, boolean fromUpperRow);

    /**
     * Picks an extra card granted by an Inventor effect.
     */
    void pickExtraCard(RoomId roomId, String cardName);

    /**
     * Ends the current player's turn.
     */
    void endTurn(RoomId roomId);

    /**
     * Skips an optional extra turn.
     */
    void skipExtraTurn(RoomId roomId);
}
