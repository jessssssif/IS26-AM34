package it.polimi.ingsw.server.network;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Map;

class ServerConnectionRegistryTest {

    @Test
    void roomSinkLookupReturnsOnlyBoundPlayers() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        RoomId roomId = new RoomId("room-1");

        AtomicInteger pushedA = new AtomicInteger(0);
        AtomicInteger pushedB = new AtomicInteger(0);
        ClientEventSink sinkA = ignored -> pushedA.incrementAndGet();
        ClientEventSink sinkB = ignored -> pushedB.incrementAndGet();

        ConnectionId aliceConn = new ConnectionId("c1");
        ConnectionId bobConn = new ConnectionId("c2");
        registry.register(aliceConn, "Alice", sinkA, TransportType.TCP);
        registry.register(bobConn, "Bob", sinkB, TransportType.RMI);
        // Only Alice is bound to the room. The new API takes a
        // ConnectionId (the registry is multi-valued, so a nickname
        // alone is no longer a unique addressing key).
        registry.bindRoom(aliceConn, roomId);

        assertEquals(1, registry.getRoomSinks(roomId).size());
        // Both connections are still reachable by their id.
        assertTrue(registry.getSink(aliceConn).isPresent());
        assertTrue(registry.getSink(bobConn).isPresent());
        // Alice is in the room and visible via the (nickname, roomId) lookup;
        // Bob is not — that tuple should resolve to empty.
        assertTrue(registry.getSinkInRoom("Alice", roomId).isPresent());
        assertTrue(registry.getSinkInRoom("Bob", roomId).isEmpty());

        NetworkEvent event = new NetworkEvent("PING", "Alice", roomId, Map.of());
        registry.getRoomSinks(roomId).forEach(sink -> sink.pushEvent(event));

        assertEquals(1, pushedA.get());
        assertEquals(0, pushedB.get());
    }
}
