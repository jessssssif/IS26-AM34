package it.polimi.ingsw.shared.transport.rmi;

import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.rmi.RemoteException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Contract test for {@link RemoteClientCallback}: a plain (non-exported)
 * implementation can be invoked directly for both the server-push event
 * method and the heartbeat request method, each declaring
 * {@link RemoteException} as required by {@link java.rmi.Remote}.
 */
class RemoteClientCallbackTest {

    private static final class RecordingCallback implements RemoteClientCallback {
        final AtomicReference<NetworkResponse> lastEvent = new AtomicReference<>();
        final AtomicInteger heartbeatRequests = new AtomicInteger();

        @Override
        public void onServerEvent(NetworkResponse event) throws RemoteException {
            lastEvent.set(event);
        }

        @Override
        public void onHeartbeatRequest() throws RemoteException {
            heartbeatRequests.incrementAndGet();
        }
    }

    @Test
    void onServerEventReceivesThePushedEvent() throws RemoteException {
        RecordingCallback callback = new RecordingCallback();
        NetworkResponse event = new NetworkResponse("YOUR_TURN", "Alice", new RoomId("room-1"), Map.of());

        callback.onServerEvent(event);

        assertEquals(event, callback.lastEvent.get());
    }

    @Test
    void onHeartbeatRequestIsInvokable() throws RemoteException {
        RecordingCallback callback = new RecordingCallback();

        callback.onHeartbeatRequest();
        callback.onHeartbeatRequest();

        assertEquals(2, callback.heartbeatRequests.get());
    }
}
