package it.polimi.ingsw.shared.protocol;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Contract test for {@link ClientEventSink}: verifies that
 * {@link ClientEventSink#pushEvent(NetworkResponse)} delivers the exact
 * event instance passed to it to a simple implementation.
 */
class ClientEventSinkTest {

    @Test
    void pushEventDeliversTheGivenEventToTheImplementation() {
        AtomicReference<NetworkResponse> received = new AtomicReference<>();
        ClientEventSink sink = received::set;

        NetworkResponse event = new NetworkResponse("YOUR_TURN", "Alice", new RoomId("room-1"), Map.of());
        sink.pushEvent(event);

        assertEquals(event, received.get());
    }
}
