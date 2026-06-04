package it.polimi.ingsw.client.middleware;

import it.polimi.ingsw.client.transport.ClientTransport;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.protocol.Action;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.ServerProxy;

import java.util.Map;
import java.util.Objects;

/**
 * Single concrete implementation of {@link ServerProxy}. Holds a
 * {@link ClientTransport} and delegates every request to it; the
 * transport (TCP, RMI, ...) is chosen at construction time.
 *
 * <p>Common request fields ({@code nickname}, {@code roomId}) live
 * only at the top level of the request, never duplicated in the
 * payload. The verb is taken from the {@link Action} enum so typos
 * fail to compile.
 */
public class ServerProxyImpl implements ServerProxy {

    private final ClientTransport transport;

    /** Connected nickname; set during {@link #connect}. */
    private volatile String nickname;

    public ServerProxyImpl(ClientTransport transport) {
        this.transport = Objects.requireNonNull(transport, "transport cannot be null");
    }

    // ── Lifecycle ─────────────────────────────────────────────────────

    @Override
    public boolean connect(String host, int port, String nickname) {
        boolean accepted = transport.connect(host, port, nickname);
        if (accepted) {
            this.nickname = IdentityNormalizer.normalizeNickname(nickname);
        }
        return accepted;
    }

    @Override
    public void disconnect() {
        transport.disconnect();
    }

    @Override
    public void setEventSink(ClientEventSink eventSink) {
        transport.setEventSink(eventSink);
    }

    // ── Lobby ─────────────────────────────────────────────────────────

    @Override
    public void createRoom(int targetPlayers) {
        transport.sendLobbyRequest(new NetworkRequest(Action.CREATE_ROOM.name(), nickname, null,
                Map.of("targetPlayers", targetPlayers)));
    }

    @Override
    public void joinRoom(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendLobbyRequest(new NetworkRequest(Action.JOIN_ROOM.name(), nickname, roomId, Map.of()));
    }

    @Override
    public void leaveRoom(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendLobbyRequest(new NetworkRequest(Action.LEAVE_ROOM.name(), nickname, roomId, Map.of()));
    }

    @Override
    public void markReady(RoomId roomId, boolean ready) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendLobbyRequest(new NetworkRequest(Action.MARK_READY.name(), nickname, roomId,
                Map.of("ready", ready)));
    }

    @Override
    public void startRoom(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendLobbyRequest(new NetworkRequest(Action.START_ROOM.name(), nickname, roomId, Map.of()));
    }

    @Override
    public void reconnect(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.RECONNECT.name(), nickname, roomId, Map.of()));
    }

    @Override
    public void listOpenRooms() {
        transport.sendLobbyRequest(new NetworkRequest(Action.LIST_OPEN_ROOMS.name(), nickname, null, Map.of()));
    }

    // ── Match ─────────────────────────────────────────────────────────

    @Override
    public void chooseColor(RoomId roomId, Color color) {
        Objects.requireNonNull(roomId, "roomId");
        Objects.requireNonNull(color, "color");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.COLOR_CHOICE.name(), nickname, roomId,
                Map.of("color", color.name())));
    }

    @Override
    public void placeTotem(RoomId roomId, int tileIndex) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.PLACE_TOTEM.name(), nickname, roomId,
                Map.of("tileIndex", tileIndex)));
    }

    @Override
    public void pickCard(RoomId roomId, boolean fromUpperRow, int position) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.PICK_CARD.name(), nickname, roomId,
                Map.of("fromUpperRow", fromUpperRow, "position", position)));
    }

    @Override
    public void pickExtraCard(RoomId roomId, int position) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.EXTRA_CARD_PICK.name(), nickname, roomId,
                Map.of("position", position)));
    }

    @Override
    public void endTurn(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.END_TURN.name(), nickname, roomId, Map.of()));
    }

    @Override
    public void skipExtraTurn(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.SKIP_EXTRA_TURN.name(), nickname, roomId, Map.of()));
    }

    @Override
    public void sendNextRoundAck(RoomId roomId) {
        Objects.requireNonNull(roomId, "roomId");
        transport.sendRoomRequest(roomId, new NetworkRequest(Action.NEXT_ROUND_ACK.name(), nickname, roomId, Map.of()));
    }

}