package it.polimi.ingsw.shared.transport.rmi;

import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * RMI entrypoint exposed by the server to clients.
 */
public interface RemoteServerApi extends Remote {

    void registerClient(String nickname, RemoteClientCallback callback) throws RemoteException;

    void unregisterClient(String nickname) throws RemoteException;

    void submitLobbyRequest(NetworkRequest request) throws RemoteException;

    void submitRoomRequest(RoomId roomId, NetworkRequest request) throws RemoteException;

    List<String> listOpenRoomIds() throws RemoteException;

    /**
     * Heartbeat :
     *  Chiamato dal client per rispondere a un heartbeat PING
     * @param nickname nickname del client
     * @throws RemoteException in caso di errore di rete
     */

    void heartbeatPong(String nickname) throws RemoteException;

}

