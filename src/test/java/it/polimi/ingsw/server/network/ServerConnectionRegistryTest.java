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

class ServerConnectionRegistryTest {

    @Test
    void roomSinkLookupReturnsOnlyBoundPlayers() {
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        RoomId roomId = new RoomId("room-1");

        AtomicInteger pushedA = new AtomicInteger(0);
        AtomicInteger pushedB = new AtomicInteger(0);
        ClientEventSink sinkA = ignored -> pushedA.incrementAndGet();
        ClientEventSink sinkB = ignored -> pushedB.incrementAndGet();

        registry.register(new ConnectionId("c1"), "Alice", sinkA, TransportType.TCP);
        registry.register(new ConnectionId("c2"), "Bob", sinkB, TransportType.RMI);
        registry.bindRoom("Alice", roomId);

        assertEquals(1, registry.getRoomSinks(roomId).size());
        assertTrue(registry.getSink("Alice").isPresent());
        assertTrue(registry.getSink("Bob").isPresent());

        NetworkEvent event = new NetworkEvent("PING", "Alice", roomId, java.util.Map.of());
        registry.getRoomSinks(roomId).forEach(sink -> sink.pushEvent(event));

        assertEquals(1, pushedA.get());
        assertEquals(0, pushedB.get());
    }
}
