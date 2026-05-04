package it.polimi.ingsw.shared.transport.tcp;

import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TcpMessageCodecTest {

    private final TcpMessageCodec codec = new TcpMessageCodec();

    @Test
    void decodeLegacyStartGameMapsToLobbyStartRoomAction() {
        String raw = """
                {"command":"START_GAME","nickname":"Alice","roomId":"room-7","playerCount":3}
                """;

        NetworkRequest request = codec.decodeRequest(raw);

        assertEquals("START_ROOM", request.action());
        assertEquals("Alice", request.nickname());
        assertEquals("room-7", request.roomId().value());
        assertEquals(3, ((Number) request.payload().get("playerCount")).intValue());
    }

    @Test
    void decodeLegacyPickCardPreservesPayloadFields() {
        String raw = """
                {"command":"PICK_CARD","nickname":"Bob","cardType":"CHARACTER","cardName":"HUNTER","fromUpperRow":true}
                """;

        NetworkRequest request = codec.decodeRequest(raw);

        assertEquals("PICK_CARD", request.action());
        assertEquals("Bob", request.nickname());
        assertNull(request.roomId());
        assertEquals("CHARACTER", request.payload().get("cardType"));
        assertEquals("HUNTER", request.payload().get("cardName"));
        assertEquals(Boolean.TRUE, request.payload().get("fromUpperRow"));
    }

    @Test
    void decodeCanonicalRequestPassesThroughAsIs() {
        String raw = """
                {"action":"MARK_READY","nickname":"Alice","roomId":"room-1","payload":{"ready":true}}
                """;

        NetworkRequest request = codec.decodeRequest(raw);

        assertEquals("MARK_READY", request.action());
        assertEquals("Alice", request.nickname());
        assertEquals("room-1", request.roomId().value());
        assertEquals(Boolean.TRUE, request.payload().get("ready"));
    }

    @Test
    void encodeEventUsesLegacyFriendlyFlatJson() {
        NetworkEvent event = new NetworkEvent(
                "ROOM_STARTED",
                "Alice",
                new RoomId("room-1"),
                Map.of("foo", "bar")
        );

        String encoded = codec.encodeEvent(event);

        assertTrue(encoded.contains("\"event\":\"ROOM_STARTED\""));
        assertTrue(encoded.contains("\"recipient\":\"Alice\""));
        assertTrue(encoded.contains("\"roomId\":\"room-1\""));
        assertTrue(encoded.contains("\"foo\":\"bar\""));
    }

    @Test
    void decodeEventSupportsLegacyFlatEnvelope() {
        String raw = """
                {"event":"YOUR_TURN","recipient":"Alice","roomId":"room-2","food":4,"prestige":3}
                """;

        NetworkEvent event = codec.decodeEvent(raw);

        assertEquals("YOUR_TURN", event.eventType());
        assertEquals("Alice", event.recipientNickname());
        assertEquals("room-2", event.roomId().value());
        assertEquals(4, ((Number) event.payload().get("food")).intValue());
        assertEquals(3, ((Number) event.payload().get("prestige")).intValue());
    }

    @Test
    void encodeRequestUsesCanonicalEnvelope() {
        NetworkRequest request = new NetworkRequest(
                "MARK_READY",
                "Alice",
                new RoomId("room-1"),
                Map.of("ready", true)
        );

        String encoded = codec.encodeRequest(request);

        assertTrue(encoded.contains("\"action\":\"MARK_READY\""));
        assertTrue(encoded.contains("\"nickname\":\"Alice\""));
        assertTrue(encoded.contains("\"roomId\""));
        assertTrue(encoded.contains("\"ready\":true"));
    }
}
