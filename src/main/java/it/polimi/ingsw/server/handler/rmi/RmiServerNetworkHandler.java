package it.polimi.ingsw.server.handler.rmi;

import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.shared.handler.rmi.RemoteClientCallback;
import it.polimi.ingsw.shared.handler.rmi.RemoteServerApi;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerNetworkHandler;

import java.rmi.RemoteException;
import java.util.List;

/**
 * RMI implementation of server network handler and remote API.
 */
public class RmiServerNetworkHandler implements ServerNetworkHandler, RemoteServerApi {

    public RmiServerNetworkHandler(
            ServerConnectionRegistry connectionRegistry,
            LobbyService lobbyService,
            ServerControllerApi serverControllerApi
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void start(int portOrRegistryPort) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void stop() {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void unregisterClient(ConnectionId connectionId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void attachClientToRoom(String nickname, RoomId roomId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void detachClientFromRoom(String nickname, RoomId roomId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void handleLobbyRequest(ConnectionId connectionId, NetworkRequest request) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void handleRoomRequest(ConnectionId connectionId, RoomId roomId, NetworkRequest request) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public void bind(String host, int registryPort, String bindingName) throws RemoteException {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void registerClient(String nickname, RemoteClientCallback callback) throws RemoteException {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void unregisterClient(String nickname) throws RemoteException {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void submitLobbyRequest(NetworkRequest request) throws RemoteException {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void submitRoomRequest(RoomId roomId, NetworkRequest request) throws RemoteException {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public List<String> listOpenRoomIds() throws RemoteException {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void registerClient(
            ConnectionId connectionId,
            String nickname,
            ClientEventSink eventSink,
            TransportType transportType
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
