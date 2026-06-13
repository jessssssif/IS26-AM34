package it.polimi.ingsw.shared.transport.rmi;

import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract test for {@link RemoteServerApi}: a plain (non-exported)
 * implementation can be invoked directly for every entrypoint, each
 * declaring {@link RemoteException} as required by
 * {@link java.rmi.Remote}.
 */
class RemoteServerApiTest {

    private static final class RecordingServerApi implements RemoteServerApi {
        final List<String> registered = new ArrayList<>();
        final List<String> unregistered = new ArrayList<>();
        NetworkRequest lastLobbyRequest;
        RoomId lastRoomId;
        NetworkRequest lastRoomRequest;
        final List<String> heartbeats = new ArrayList<>();

        @Override
        public void registerClient(String nickname, RemoteClientCallback callback) throws RemoteException {
            registered.add(nickname);
        }

        @Override
        public void unregisterClient(String nickname) throws RemoteException {
            unregistered.add(nickname);
        }

        @Override
        public void submitLobbyRequest(NetworkRequest request) throws RemoteException {
            lastLobbyRequest = request;
        }

        @Override
        public void submitRoomRequest(RoomId roomId, NetworkRequest request) throws RemoteException {
            lastRoomId = roomId;
            lastRoomRequest = request;
        }

        @Override
        public List<String> listOpenRoomIds() throws RemoteException {
            return List.of("room-1", "room-2");
        }

        @Override
        public void heartbeatPong(String nickname) throws RemoteException {
            heartbeats.add(nickname);
        }
    }

    private final RecordingServerApi api = new RecordingServerApi();

    @Test
    void registerAndUnregisterClientRecordNickname() throws RemoteException {
        api.registerClient("Alice", null);
        api.unregisterClient("Alice");

        assertEquals(List.of("Alice"), api.registered);
        assertEquals(List.of("Alice"), api.unregistered);
    }

    @Test
    void submitLobbyRequestRecordsTheRequest() throws RemoteException {
        NetworkRequest request = new NetworkRequest("CREATE_ROOM", "Alice", null, Map.of("targetPlayers", 3));

        api.submitLobbyRequest(request);

        assertEquals(request, api.lastLobbyRequest);
    }

    @Test
    void submitRoomRequestRecordsRoomIdAndRequest() throws RemoteException {
        RoomId roomId = new RoomId("room-1");
        NetworkRequest request = new NetworkRequest("END_TURN", "Alice", roomId, Map.of());

        api.submitRoomRequest(roomId, request);

        assertEquals(roomId, api.lastRoomId);
        assertEquals(request, api.lastRoomRequest);
    }

    @Test
    void listOpenRoomIdsReturnsTheConfiguredList() throws RemoteException {
        assertTrue(api.listOpenRoomIds().containsAll(List.of("room-1", "room-2")));
    }

    @Test
    void heartbeatPongRecordsNickname() throws RemoteException {
        api.heartbeatPong("Alice");

        assertEquals(List.of("Alice"), api.heartbeats);
    }
}
