package it.polimi.ingsw.server.network;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

/**
 * Transport-facing server handler contract.
 */
public interface ServerNetworkHandler {

    void start(int portOrRegistryPort);

    void stop();

    void registerClient(
            ConnectionId connectionId,
            String nickname,
            ClientEventSink eventSink,
            TransportType transportType
    );

    void unregisterClient(ConnectionId connectionId);

    void attachClientToRoom(String nickname, RoomId roomId);

    void detachClientFromRoom(String nickname, RoomId roomId);

    void handleLobbyRequest(ConnectionId connectionId, NetworkRequest request);

    void handleRoomRequest(ConnectionId connectionId, RoomId roomId, NetworkRequest request);
}

