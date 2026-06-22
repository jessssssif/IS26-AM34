package it.polimi.ingsw.client.middleware;

import it.polimi.ingsw.client.transport.ClientTransport;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.protocol.Action;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.VirtualServer;
import java.util.Map;
import java.util.Objects;

/**
 * Single concrete implementation of {@link VirtualServer}. Holds a
 * {@link ClientTransport} and delegates every request to it; the
 * transport (TCP, RMI, ...) is chosen at construction time.
 *
 * <p>Common request fields ({@code nickname}, {@code roomId}) live
 * only at the top level of the request, never duplicated in the
 * payload. The verb is taken from the {@link Action} enum so typos
 * fail to compile.
 *
 * <p>Every method below follows the same shape: validate non-null
 * arguments, build a {@link NetworkRequest} with {@code Action.X.name()} as
 * the verb and a payload containing only action-specific fields, and
 * delegate to
 * {@code transport.sendLobbyRequest} (for {@link Action.Scope#LOBBY}
 * actions) or {@code transport.sendRoomRequest} (for
 * {@link Action.Scope#MATCH} actions). Individual methods are documented on
 * {@link VirtualServer}; only implementation-specific notes are repeated here.
 *
 * @see it.polimi.ingsw.shared.protocol.VirtualServer
 * @see it.polimi.ingsw.client.transport.ClientTransport
 * @see it.polimi.ingsw.client.transport.ClientEventRouter
 */
public class VirtualServerImpl implements VirtualServer {

    private final ClientTransport transport;

    /** Connected nickname; set during {@link #connect}. */
    private volatile String nickname;

    /**
     * @param transport the low-level transport (TCP or RMI) this proxy
     *                   delegates to; chosen by the bootstrap
     */
    public VirtualServerImpl(ClientTransport transport) {
        this.transport = Objects.requireNonNull(transport, "transport cannot be null");
    }

    // ── Lifecycle ─────────────────────────────────────────────────────

    /**
     * Delegates to {@code transport.connect}. On success, normalises and
     * stores {@code nickname} via
     * {@link IdentityNormalizer#normalizeNickname(String)} so every request
     * built afterwards already carries the canonical form that travels on
     * the wire.
     */
    @Override
    public boolean connect(String host, int port, String nickname) {
        boolean accepted = transport.connect(host, port, nickname);
        if (accepted) {
            this.nickname = IdentityNormalizer.normalizeNickname(nickname);
        }
        return accepted;
    }

    /** Delegates to {@code transport.disconnect}. */
    @Override
    public void disconnect() {
        transport.disconnect();
    }

    /** Delegates to {@code transport.setEventSink}. */
    @Override
    public void setEventSink(ClientEventSink eventSink) {
        transport.setEventSink(eventSink);
    }

    // ── Lobby ─────────────────────────────────────────────────────────

    /** Builds a {@code CREATE_ROOM} request with {@code targetPlayers} in the payload. */
    @Override
    public void createRoom(int targetPlayers) {
        transport.sendLobbyRequest(new NetworkRequest(Action.CREATE_ROOM.name(), nickname, null,
                Map.of("targetPlayers", targetPlayers)));
    }

    /** Builds a {@code JOIN_ROOM} request with {@code roomId} on the envelope. */
    @Override
    public void joinRoom(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendLobbyRequest(new NetworkRequest(Action.JOIN_ROOM.name(), nickname, roomId, Map.of()));
    }

    /** Builds a {@code LEAVE_ROOM} request with {@code roomId} on the envelope. */
    @Override
    public void leaveRoom(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendLobbyRequest(new NetworkRequest(Action.LEAVE_ROOM.name(), nickname, roomId, Map.of()));
    }

    /** Builds a {@code MARK_READY} request with {@code ready} in the payload. */
    @Override
    public void markReady(RoomId roomId, boolean ready) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendLobbyRequest(new NetworkRequest(Action.MARK_READY.name(), nickname, roomId,
                Map.of("ready", ready)));
    }

    /** Builds a {@code START_ROOM} request with {@code roomId} on the envelope. */
    @Override
    public void startRoom(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendLobbyRequest(new NetworkRequest(Action.START_ROOM.name(), nickname, roomId, Map.of()));
    }

    /**
     * Builds a {@code RECONNECT} request. Unlike the other lobby actions,
     * this is sent via {@code transport.sendRoomRequest} since it targets an
     * in-progress match in {@code roomId} (FA4 resilience flow).
     */
    @Override
    public void reconnect(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.RECONNECT.name(), nickname, roomId, Map.of()));
    }

    /** Builds a {@code LIST_OPEN_ROOMS} request with no payload; reply arrives via {@code ROOM_LIST}. */
    @Override
    public void listOpenRooms() {
        transport.sendLobbyRequest(new NetworkRequest(Action.LIST_OPEN_ROOMS.name(), nickname, null, Map.of()));
    }

    // ── Match ─────────────────────────────────────────────────────────

    /** Builds a {@code COLOR_CHOICE} request with {@code color.name()} in the payload. */
    @Override
    public void chooseColor(RoomId roomId, Color color) {
        Objects.requireNonNull(roomId, "roomId");
        Objects.requireNonNull(color, "color");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.COLOR_CHOICE.name(), nickname, roomId,
                Map.of("color", color.name())));
    }

    /** Builds a {@code PLACE_TOTEM} request with {@code tileIndex} in the payload. */
    @Override
    public void placeTotem(RoomId roomId, int tileIndex) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.PLACE_TOTEM.name(), nickname, roomId,
                Map.of("tileIndex", tileIndex)));
    }

    /** Builds a {@code PICK_CARD} request with {@code fromUpperRow} and {@code position} in the payload. */
    @Override
    public void pickCard(RoomId roomId, boolean fromUpperRow, int position) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.PICK_CARD.name(), nickname, roomId,
                Map.of("fromUpperRow", fromUpperRow, "position", position)));
    }

    /** Builds an {@code EXTRA_CARD_PICK} request with {@code position} in the payload (always from the upper row). */
    @Override
    public void pickExtraCard(RoomId roomId, int position) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.EXTRA_CARD_PICK.name(), nickname, roomId,
                Map.of("position", position)));
    }

    /** Builds an {@code END_TURN} request with no payload. */
    @Override
    public void endTurn(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.END_TURN.name(), nickname, roomId, Map.of()));
    }

    /** Builds a {@code SKIP_EXTRA_TURN} request with no payload. */
    @Override
    public void skipExtraTurn(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.SKIP_EXTRA_TURN.name(), nickname, roomId, Map.of()));
    }

    /** Builds a {@code NEXT_ROUND_ACK} request with no payload. */
    @Override
    public void sendNextRoundAck(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.NEXT_ROUND_ACK.name(), nickname, roomId, Map.of()));
    }

}
