package it.polimi.ingsw.shared.transport.rmi;

import it.polimi.ingsw.shared.protocol.NetworkEvent;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * RMI callback exposed by the client for server push events.
 */
public interface RemoteClientCallback extends Remote {

    void onServerEvent(NetworkEvent event) throws RemoteException;

    // heartbeat server -> client
    void onHeartbeatRequest() throws RemoteException;
}

