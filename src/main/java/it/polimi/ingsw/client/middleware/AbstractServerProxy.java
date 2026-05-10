package it.polimi.ingsw.client.middleware;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.middleware.ServerProxy;
import it.polimi.ingsw.shared.protocol.Action;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.Map;
import java.util.Objects;

/**
 * Common envelope construction for {@link ServerProxy} implementations.
 * <p>
 * <p>Every {@link NetworkRequest} built here follows the rule
 * <em>"don't duplicate envelope fields in the payload"</em>:
 * {@code nickname} sits only on {@code NetworkRequest.nickname()},
 * {@code roomId} sits only on {@code NetworkRequest.roomId()}, and the
 * payload map only carries action-specific fields.
 * <p>
 * <p>The wire verb of every request comes from the
 * {@link Action} enum via {@link Action#wire()}, so a typo in the
 * action name fails to compile rather than producing a request the
 * server will reject at runtime.
 * <p>
 * <p>Subclasses override the two {@code submit*} hooks to actually
 * deliver the envelope.
 */
public abstract class AbstractServerProxy implements ServerProxy {

    /** Connected nickname; bound during {@code connect(...)} of subclasses. */
    private volatile String nickname;

    protected final String getNickname() {
        return nickname;
    }

    /**
     * Sets the connected nickname after normalising it through
     * {@link IdentityNormalizer#normalizeNickname(String)}. The
     * normalised form is what travels on the wire — the server side
     * will recognise the same player across case variations.
     */
    protected final void setNickname(String nickname) {
        this.nickname = IdentityNormalizer.normalizeNickname(nickname);
    }

    // ── Submission hooks (transport-specific) ─────────────────────────

    /**
     * Sends a lobby-scoped request. Implementations decide whether to
     * send over a TCP socket, through an RMI stub, or otherwise.
     */
    protected abstract void submitLobby(NetworkRequest request);

    /**
     * Sends a room-scoped request. {@code roomId} is non-null and is
     * also embedded in {@code request.roomId()}.
     */
    protected abstract void submitRoom(RoomId roomId, NetworkRequest request);

    // ── Lobby ─────────────────────────────────────────────────────────

    @Override
    public void createRoom(int targetPlayers) {
        submitLobby(envelope(Action.CREATE_ROOM, null, Map.of("targetPlayers", targetPlayers)));
    }

    @Override
    public void joinRoom(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        submitLobby(envelope(Action.JOIN_ROOM, roomId, Map.of()));
    }

    @Override
    public void leaveRoom(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        submitLobby(envelope(Action.LEAVE_ROOM, roomId, Map.of()));
    }

    @Override
    public void markReady(RoomId roomId, boolean ready) {
        Objects.requireNonNull(roomId, "roomId");
        submitLobby(envelope(Action.MARK_READY, roomId, Map.of("ready", ready)));
    }

    @Override
    public void startRoom(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        submitLobby(envelope(Action.START_ROOM, roomId, Map.of()));
    }

    @Override
    public void reconnect(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        submitRoom(roomId, envelope(Action.RECONNECT, roomId, Map.of()));
    }

    @Override
    public void listOpenRooms() {
        submitLobby(envelope(Action.LIST_OPEN_ROOMS, null, Map.of()));
    }

    // ── Match ─────────────────────────────────────────────────────────

    @Override
    public void chooseColor(RoomId roomId, Color color) {
        Objects.requireNonNull(roomId, "roomId");
        Objects.requireNonNull(color, "color");
        submitRoom(roomId, envelope(Action.COLOR_CHOICE, roomId, Map.of("color", color.name())));
    }

    @Override
    public void placeTotem(RoomId roomId, int tileIndex) {
        Objects.requireNonNull(roomId, "roomId");
        submitRoom(roomId, envelope(Action.PLACE_TOTEM, roomId, Map.of("tileIndex", tileIndex)));
    }

    @Override
    public void pickCard(RoomId roomId, String cardName, boolean fromUpperRow, int position) {
        Objects.requireNonNull(roomId, "roomId");
        Objects.requireNonNull(cardName, "cardName");
        submitRoom(roomId, envelope(Action.PICK_CARD, roomId,
                Map.of("cardName", cardName, "fromUpperRow", fromUpperRow, "position", position)));
    }

    @Override
    public void pickExtraCard(RoomId roomId, String cardName, int position) {
        Objects.requireNonNull(roomId, "roomId");
        Objects.requireNonNull(cardName, "cardName");
        submitRoom(roomId, envelope(Action.EXTRA_CARD_PICK, roomId,
                Map.of("cardName", cardName, "position", position)));
    }

    @Override
    public void endTurn(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        submitRoom(roomId, envelope(Action.END_TURN, roomId, Map.of()));
    }

    @Override
    public void skipExtraTurn(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        submitRoom(roomId, envelope(Action.SKIP_EXTRA_TURN, roomId, Map.of()));
    }

    // ── Helper ────────────────────────────────────────────────────────

    private NetworkRequest envelope(Action action, RoomId roomId, Map<String, Object> payload) {
        return new NetworkRequest(action.wire(), nickname, roomId, payload);
    }
}
