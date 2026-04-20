package it.polimi.ingsw.client.handler;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

/**
 * Transport-agnostic client-side network handler contract.
 */
public interface ClientNetworkHandler {

    void connect(String host, int port, String nickname);

    void disconnect();

    void sendLobbyRequest(NetworkRequest request);

    void sendRoomRequest(RoomId roomId, NetworkRequest request);

    void setEventSink(ClientEventSink eventSink);

    TransportType getTransportType();
}
