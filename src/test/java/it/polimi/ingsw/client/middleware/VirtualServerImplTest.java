package it.polimi.ingsw.client.middleware;

import it.polimi.ingsw.client.transport.ClientTransport;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.protocol.Action;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link VirtualServerImpl}, the single concrete {@link it.polimi.ingsw.shared.protocol.VirtualServer}
 * implementation that translates each proxy call into a {@link NetworkRequest}
 * and dispatches it to a {@link ClientTransport}.
 *
 * <p>Covers:
 * <ul>
 *   <li>Connection lifecycle (connect/disconnect/setEventSink) delegate to
 *       the transport, and {@code connect} normalises the nickname
 *       (lower-case, trimmed) only on success.</li>
 *   <li>Every lobby/match request method builds the expected
 *       {@link NetworkRequest} — correct {@link Action} wire name, the
 *       normalised {@code nickname}, the {@code roomId}, and the payload —
 *       and dispatches it via the correct transport method
 *       ({@code sendLobbyRequest} vs {@code sendRoomRequest}).</li>
 *   <li>Null-{@code roomId} guards on every room-scoped method.</li>
 * </ul>
 *
 * <p>The {@link ClientTransport} collaborator is mocked with Mockito; no
 * real socket or RMI export is involved.
 */
class VirtualServerImplTest {

    private ClientTransport transport;
    private VirtualServerImpl proxy;

    @BeforeEach
    void setUp() {
        transport = mock(ClientTransport.class);
        proxy = new VirtualServerImpl(transport);
    }

    // ── Construction ─────────────────────────────────────────────────────

    @Test
    void constructorRejectsNullTransport() {
        assertThrows(NullPointerException.class, () -> new VirtualServerImpl(null));
    }

    // ── Connection lifecycle ─────────────────────────────────────────────

    @Test
    void connectDelegatesToTransportAndReturnsItsResult() {
        when(transport.connect("localhost", 12345, "Alice")).thenReturn(true);

        boolean result = proxy.connect("localhost", 12345, "Alice");

        assertTrue(result);
        verify(transport).connect("localhost", 12345, "Alice");
    }

    @Test
    void connectReturnsFalseWhenTransportRejects() {
        when(transport.connect(anyString(), anyInt(), anyString())).thenReturn(false);

        boolean result = proxy.connect("localhost", 12345, "Alice");

        assertFalse(result);
    }

    @Test
    void connectNormalisesNicknameForSubsequentRequestsOnSuccess() {
        when(transport.connect("localhost", 12345, "Alice")).thenReturn(true);
        proxy.connect("localhost", 12345, "Alice");

        proxy.listOpenRooms();

        ArgumentCaptor<NetworkRequest> captor = ArgumentCaptor.forClass(NetworkRequest.class);
        verify(transport).sendLobbyRequest(captor.capture());
        assertEquals("alice", captor.getValue().nickname(), "nickname must be normalised to lower-case");
    }

    @Test
    void connectDoesNotSetNicknameWhenTransportRejects() {
        when(transport.connect(anyString(), anyInt(), anyString())).thenReturn(false);
        proxy.connect("localhost", 12345, "Alice");

        proxy.listOpenRooms();

        ArgumentCaptor<NetworkRequest> captor = ArgumentCaptor.forClass(NetworkRequest.class);
        verify(transport).sendLobbyRequest(captor.capture());
        assertNull(captor.getValue().nickname(), "nickname must remain unset when connect was rejected");
    }

    @Test
    void disconnectDelegatesToTransport() {
        proxy.disconnect();

        verify(transport).disconnect();
    }

    @Test
    void setEventSinkDelegatesToTransport() {
        ClientEventSink sink = event -> { };

        proxy.setEventSink(sink);

        verify(transport).setEventSink(sink);
    }

    // ── Lobby surface ────────────────────────────────────────────────────

    @Test
    void createRoomSendsLobbyRequestWithTargetPlayersPayload() {
        connectAs("alice");

        proxy.createRoom(4);

        NetworkRequest req = captureLobbyRequest();
        assertEquals(Action.CREATE_ROOM.wire(), req.action());
        assertEquals("alice", req.nickname());
        assertNull(req.roomId());
        assertEquals(4, req.payload().get("targetPlayers"));
    }

    @Test
    void joinRoomSendsLobbyRequestWithRoomId() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-1");

        proxy.joinRoom(roomId);

        NetworkRequest req = captureLobbyRequest();
        assertEquals(Action.JOIN_ROOM.wire(), req.action());
        assertEquals("alice", req.nickname());
        assertEquals(roomId, req.roomId());
        assertTrue(req.payload().isEmpty());
    }

    @Test
    void joinRoomRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.joinRoom(null));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void leaveRoomSendsLobbyRequestWithRoomId() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-2");

        proxy.leaveRoom(roomId);

        NetworkRequest req = captureLobbyRequest();
        assertEquals(Action.LEAVE_ROOM.wire(), req.action());
        assertEquals(roomId, req.roomId());
    }

    @Test
    void leaveRoomRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.leaveRoom(null));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void markReadySendsLobbyRequestWithReadyPayload() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-3");

        proxy.markReady(roomId, true);

        NetworkRequest req = captureLobbyRequest();
        assertEquals(Action.MARK_READY.wire(), req.action());
        assertEquals(roomId, req.roomId());
        assertEquals(true, req.payload().get("ready"));
    }

    @Test
    void markReadyWithFalseSendsFalsePayload() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-3");

        proxy.markReady(roomId, false);

        NetworkRequest req = captureLobbyRequest();
        assertEquals(false, req.payload().get("ready"));
    }

    @Test
    void markReadyRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.markReady(null, true));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void startRoomSendsLobbyRequestWithRoomId() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-4");

        proxy.startRoom(roomId);

        NetworkRequest req = captureLobbyRequest();
        assertEquals(Action.START_ROOM.wire(), req.action());
        assertEquals(roomId, req.roomId());
    }

    @Test
    void startRoomRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.startRoom(null));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void reconnectSendsRoomRequestWithRoomId() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-5");

        proxy.reconnect(roomId);

        NetworkRequest req = captureRoomRequest(roomId);
        assertEquals(Action.RECONNECT.wire(), req.action());
        assertEquals(roomId, req.roomId());
        // reconnect goes through sendRoomRequest, not sendLobbyRequest
        verify(transport, never()).sendLobbyRequest(any());
    }

    @Test
    void reconnectRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.reconnect(null));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void listOpenRoomsSendsLobbyRequestWithNoRoomIdAndEmptyPayload() {
        connectAs("alice");

        proxy.listOpenRooms();

        NetworkRequest req = captureLobbyRequest();
        assertEquals(Action.LIST_OPEN_ROOMS.wire(), req.action());
        assertNull(req.roomId());
        assertTrue(req.payload().isEmpty());
    }

    // ── Match surface ────────────────────────────────────────────────────

    @Test
    void chooseColorSendsRoomRequestWithColorPayload() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-6");

        proxy.chooseColor(roomId, Color.RED);

        NetworkRequest req = captureRoomRequest(roomId);
        assertEquals(Action.COLOR_CHOICE.wire(), req.action());
        assertEquals(roomId, req.roomId());
        assertEquals("RED", req.payload().get("color"));
    }

    @Test
    void chooseColorRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.chooseColor(null, Color.RED));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void chooseColorRejectsNullColor() {
        assertThrows(NullPointerException.class, () -> proxy.chooseColor(new RoomId("room-6"), null));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void placeTotemSendsRoomRequestWithTileIndexPayload() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-7");

        proxy.placeTotem(roomId, 3);

        NetworkRequest req = captureRoomRequest(roomId);
        assertEquals(Action.PLACE_TOTEM.wire(), req.action());
        assertEquals(3, req.payload().get("tileIndex"));
    }

    @Test
    void placeTotemRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.placeTotem(null, 3));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void pickCardSendsRoomRequestWithRowAndPositionPayload() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-8");

        proxy.pickCard(roomId, true, 2);

        NetworkRequest req = captureRoomRequest(roomId);
        assertEquals(Action.PICK_CARD.wire(), req.action());
        assertEquals(true, req.payload().get("fromUpperRow"));
        assertEquals(2, req.payload().get("position"));
    }

    @Test
    void pickCardRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.pickCard(null, true, 2));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void pickExtraCardSendsRoomRequestWithPositionPayload() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-9");

        proxy.pickExtraCard(roomId, 1);

        NetworkRequest req = captureRoomRequest(roomId);
        assertEquals(Action.EXTRA_CARD_PICK.wire(), req.action());
        assertEquals(1, req.payload().get("position"));
    }

    @Test
    void pickExtraCardRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.pickExtraCard(null, 1));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void endTurnSendsRoomRequestWithEmptyPayload() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-10");

        proxy.endTurn(roomId);

        NetworkRequest req = captureRoomRequest(roomId);
        assertEquals(Action.END_TURN.wire(), req.action());
        assertTrue(req.payload().isEmpty());
    }

    @Test
    void endTurnRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.endTurn(null));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void skipExtraTurnSendsRoomRequestWithEmptyPayload() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-11");

        proxy.skipExtraTurn(roomId);

        NetworkRequest req = captureRoomRequest(roomId);
        assertEquals(Action.SKIP_EXTRA_TURN.wire(), req.action());
        assertTrue(req.payload().isEmpty());
    }

    @Test
    void skipExtraTurnRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.skipExtraTurn(null));
        verifyNoMoreInteractions(transport);
    }

    @Test
    void sendNextRoundAckSendsRoomRequestWithEmptyPayload() {
        connectAs("alice");
        RoomId roomId = new RoomId("room-12");

        proxy.sendNextRoundAck(roomId);

        NetworkRequest req = captureRoomRequest(roomId);
        assertEquals(Action.NEXT_ROUND_ACK.wire(), req.action());
        assertTrue(req.payload().isEmpty());
    }

    @Test
    void sendNextRoundAckRejectsNullRoomId() {
        assertThrows(NullPointerException.class, () -> proxy.sendNextRoundAck(null));
        verifyNoMoreInteractions(transport);
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private void connectAs(String nickname) {
        when(transport.connect(anyString(), anyInt(), eq(nickname))).thenReturn(true);
        proxy.connect("localhost", 12345, nickname);
    }

    private NetworkRequest captureLobbyRequest() {
        ArgumentCaptor<NetworkRequest> captor = ArgumentCaptor.forClass(NetworkRequest.class);
        verify(transport).sendLobbyRequest(captor.capture());
        return captor.getValue();
    }

    private NetworkRequest captureRoomRequest(RoomId roomId) {
        ArgumentCaptor<NetworkRequest> captor = ArgumentCaptor.forClass(NetworkRequest.class);
        verify(transport).sendRoomRequest(eq(roomId), captor.capture());
        return captor.getValue();
    }
}
