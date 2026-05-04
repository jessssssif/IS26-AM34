package it.polimi.ingsw.server.transport;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

/**
 * Transport-facing server.transport contract.
 */
public interface ServerTransport {

    void start(int portOrRegistryPort);

    void stop();

    void registerClient(
            ConnectionId connectionId,
            String nickname,
            ClientEventSink eventSink,
            TransportType transportType
    );

    void unregisterClient(ConnectionId connectionId);
    void handleLobbyRequest(ConnectionId connectionId, NetworkRequest request);

    void handleRoomRequest(ConnectionId connectionId, RoomId roomId, NetworkRequest request);
}

