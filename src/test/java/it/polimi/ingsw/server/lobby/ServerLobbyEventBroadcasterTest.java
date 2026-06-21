package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ServerLobbyEventBroadcaster}: verifies that lobby-wide events reach
 * lobby members and members of the target room, that unicast events go only
 * to the named recipient's connections, and that {@code notifyRoomClosed}
 * releases the room's connections back to the lobby.
 */
class ServerLobbyEventBroadcasterTest {

    /** Simple recording sink so tests can assert exactly which events a client received. */
    private static final class RecordingSink implements ClientEventSink {
        final List<NetworkResponse> received = new ArrayList<>();

        @Override
        public void pushEvent(NetworkResponse event) {
            received.add(event);
        }

        boolean hasEventType(String type) {
            return received.stream().anyMatch(e -> Objects.equals(e.eventType(), type));
        }
    }

    @Test
    void constructorRejectsNullRegistry() {
        assertThrows(NullPointerException.class, () -> new ServerLobbyEventBroadcaster(null));
    }

    @Test
    void notifyRoomCreatedReachesLobbyMemberButNotMemberOfOtherRoom() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink lobbySink = new RecordingSink();
        RecordingSink otherRoomSink = new RecordingSink();

        ConnectionId lobbyConn = new ConnectionId("c-lobby");
        ConnectionId otherRoomConn = new ConnectionId("c-other");
        registry.register(lobbyConn, "alice", lobbySink, TransportType.TCP);
        registry.register(otherRoomConn, "bob", otherRoomSink, TransportType.TCP);
        registry.bindRoom(otherRoomConn, new RoomId("room-other"));

        RoomId newRoom = new RoomId("room-new");
        RoomSummaryView summary = new RoomSummaryView(
                newRoom, "carol", 3, 1, 2, RoomState.OPEN, List.of());

        broadcaster.notifyRoomCreated(summary);

        assertTrue(lobbySink.hasEventType("ROOM_CREATED"), "Lobby member must receive ROOM_CREATED");
        assertTrue(otherRoomSink.received.isEmpty(), "Member of another room must not receive ROOM_CREATED");
    }

    @Test
    void notifyRoomUpdatedReachesMembersOfTheTargetRoom() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink memberSink = new RecordingSink();
        ConnectionId memberConn = new ConnectionId("c-member");
        registry.register(memberConn, "alice", memberSink, TransportType.TCP);

        RoomId roomId = new RoomId("room-1");
        registry.bindRoom(memberConn, roomId);

        RoomSummaryView summary = new RoomSummaryView(
                roomId, "alice", 3, 1, 2, RoomState.OPEN, List.of());
        broadcaster.notifyRoomUpdated(summary);

        assertTrue(memberSink.hasEventType("ROOM_UPDATED"));
        NetworkResponse event = memberSink.received.get(0);
        assertEquals(summary, event.payload().get("room"));
    }

    @Test
    void notifyRoomClosedUnbindsRoomConnectionsAndStillNotifiesThem() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink memberSink = new RecordingSink();
        ConnectionId memberConn = new ConnectionId("c-member");
        registry.register(memberConn, "alice", memberSink, TransportType.TCP);

        RoomId roomId = new RoomId("room-1");
        registry.bindRoom(memberConn, roomId);

        broadcaster.notifyRoomClosed(roomId);

        assertTrue(memberSink.hasEventType("ROOM_CLOSED"));
        NetworkResponse event = memberSink.received.stream()
                .filter(e -> "ROOM_CLOSED".equals(e.eventType()))
                .findFirst().orElseThrow();
        assertEquals(roomId.value(), event.payload().get("roomId"));

        // After close, the connection is no longer bound to the (now dead) room,
        // so getRoomOf must be empty.
        assertEquals(java.util.Optional.empty(), registry.getRoomOf(memberConn));
    }

    @Test
    void notifyRoomStartedBroadcastsToLobbyAndRoom() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink memberSink = new RecordingSink();
        ConnectionId memberConn = new ConnectionId("c-member");
        registry.register(memberConn, "alice", memberSink, TransportType.TCP);
        RoomId roomId = new RoomId("room-1");
        registry.bindRoom(memberConn, roomId);

        broadcaster.notifyRoomStarted(roomId);

        assertTrue(memberSink.hasEventType("ROOM_STARTED"));
        NetworkResponse event = memberSink.received.get(0);
        assertEquals(roomId.value(), event.payload().get("roomId"));
    }

    @Test
    void notifyConnectionReadyUnicastsWithZombieRoomAndMatchEndedFlags() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink aliceSink = new RecordingSink();
        ConnectionId aliceConn = new ConnectionId("c-alice");
        registry.register(aliceConn, "alice", aliceSink, TransportType.TCP);

        RoomId zombieRoom = new RoomId("room-zombie");
        broadcaster.notifyConnectionReady("alice", zombieRoom, true);

        assertTrue(aliceSink.hasEventType("CONNECTION_READY"));
        NetworkResponse event = aliceSink.received.get(0);
        assertEquals("alice", event.recipientNickname());
        assertEquals(zombieRoom.value(), event.payload().get("zombieRoomId"));
        assertEquals(true, event.payload().get("matchEnded"));
    }

    @Test
    void notifyConnectionReadyWithoutZombieRoomOmitsZombieRoomIdKey() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink aliceSink = new RecordingSink();
        ConnectionId aliceConn = new ConnectionId("c-alice");
        registry.register(aliceConn, "alice", aliceSink, TransportType.TCP);

        broadcaster.notifyConnectionReady("alice", null, false);

        NetworkResponse event = aliceSink.received.get(0);
        assertFalse(event.payload().containsKey("zombieRoomId"));
        assertEquals(false, event.payload().get("matchEnded"));
    }

    @Test
    void notifyRoomListUnicastsToRecipientOnly() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink aliceSink = new RecordingSink();
        RecordingSink bobSink = new RecordingSink();
        registry.register(new ConnectionId("c-alice"), "alice", aliceSink, TransportType.TCP);
        registry.register(new ConnectionId("c-bob"), "bob", bobSink, TransportType.TCP);

        broadcaster.notifyRoomList("alice", List.of());

        assertTrue(aliceSink.hasEventType("ROOM_LIST"));
        assertTrue(bobSink.received.isEmpty(), "ROOM_LIST must not be broadcast to other clients");
    }

    @Test
    void notifyRoomJoinedAndLeftCarryNicknameAndRoomId() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink memberSink = new RecordingSink();
        ConnectionId memberConn = new ConnectionId("c-member");
        registry.register(memberConn, "alice", memberSink, TransportType.TCP);
        RoomId roomId = new RoomId("room-1");
        registry.bindRoom(memberConn, roomId);

        broadcaster.notifyRoomJoined("bob", roomId);
        broadcaster.notifyRoomLeft("bob", roomId);

        assertTrue(memberSink.hasEventType("ROOM_JOINED"));
        assertTrue(memberSink.hasEventType("ROOM_LEFT"));
        NetworkResponse joined = memberSink.received.stream()
                .filter(e -> "ROOM_JOINED".equals(e.eventType())).findFirst().orElseThrow();
        assertEquals("bob", joined.payload().get("nickname"));
        assertEquals(roomId.value(), joined.payload().get("roomId"));
    }

    @Test
    void notifyRoomReadyChangedCarriesReadyFlag() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink memberSink = new RecordingSink();
        ConnectionId memberConn = new ConnectionId("c-member");
        registry.register(memberConn, "alice", memberSink, TransportType.TCP);
        RoomId roomId = new RoomId("room-1");
        registry.bindRoom(memberConn, roomId);

        broadcaster.notifyRoomReadyChanged("alice", roomId, true);

        NetworkResponse event = memberSink.received.get(0);
        assertEquals("ROOM_READY_CHANGED", event.eventType());
        assertEquals("alice", event.payload().get("nickname"));
        assertEquals(roomId.value(), event.payload().get("roomId"));
        assertEquals(true, event.payload().get("ready"));
    }

    @Test
    void notifyLobbyErrorUnicastsToRecipientWhenPresent() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink aliceSink = new RecordingSink();
        registry.register(new ConnectionId("c-alice"), "alice", aliceSink, TransportType.TCP);

        broadcaster.notifyLobbyError("alice", "boom");

        NetworkResponse event = aliceSink.received.get(0);
        assertEquals("LOBBY_ERROR", event.eventType());
        assertEquals("boom", event.payload().get("message"));
    }

    @Test
    void notifyLobbyErrorWithNullRecipientDoesNothing() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink aliceSink = new RecordingSink();
        registry.register(new ConnectionId("c-alice"), "alice", aliceSink, TransportType.TCP);

        // Must not throw and must not push to anyone.
        broadcaster.notifyLobbyError(null, "boom");

        assertTrue(aliceSink.received.isEmpty());
    }

    @Test
    void unicastToUnknownNicknameIsSilentlyIgnored() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        // No connections registered at all; must not throw.
        assertDoesNotThrow(() -> {
            broadcaster.notifyConnectionReady("ghost", null, false);
            broadcaster.notifyRoomList("ghost", List.of());
        });
    }

    @Test
    void unicastReachesOnlyTheNamedRecipientNotOtherNicknames() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerLobbyEventBroadcaster broadcaster = new ServerLobbyEventBroadcaster(registry);

        RecordingSink aliceSink = new RecordingSink();
        RecordingSink bobSink = new RecordingSink();
        registry.register(new ConnectionId("c-alice"), "alice", aliceSink, TransportType.TCP);
        registry.register(new ConnectionId("c-bob"), "bob", bobSink, TransportType.TCP);

        broadcaster.notifyConnectionReady("alice", null, false);

        assertTrue(aliceSink.hasEventType("CONNECTION_READY"));
        assertTrue(bobSink.received.isEmpty());
    }
}
