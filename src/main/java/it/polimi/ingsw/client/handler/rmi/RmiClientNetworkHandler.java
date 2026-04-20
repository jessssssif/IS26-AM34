package it.polimi.ingsw.client.handler.rmi;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.shared.handler.rmi.RemoteClientCallback;

import java.rmi.RemoteException;

/**
 * RMI implementation of client network handler.
 */
public class RmiClientNetworkHandler implements ClientNetworkHandler, RemoteClientCallback {

    public RmiClientNetworkHandler() {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public void lookupAndConnect(
            String host,
            int registryPort,
            String bindingName,
            String nickname
    ) throws RemoteException {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void connect(String host, int port, String nickname) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void disconnect() {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void sendLobbyRequest(NetworkRequest request) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void sendRoomRequest(RoomId roomId, NetworkRequest request) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void setEventSink(ClientEventSink eventSink) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public TransportType getTransportType() {
        return TransportType.RMI;
    }

    @Override
    public void onServerEvent(NetworkEvent event) throws RemoteException {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
