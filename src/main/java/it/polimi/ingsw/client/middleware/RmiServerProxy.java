package it.polimi.ingsw.client.middleware;

import it.polimi.ingsw.client.transport.rmi.RmiClientTransport;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

import java.rmi.RemoteException;
import java.util.Objects;

/**
 * RMI implementation of {@link it.polimi.ingsw.shared.middleware.ServerProxy
 * ServerProxy}. Wraps an {@link RmiClientTransport} and delegates raw
 * envelope I/O to it.
 */
public class RmiServerProxy extends AbstractServerProxy {

    private final RmiClientTransport transport;

    /** Convenience constructor that creates a fresh transport. */
    public RmiServerProxy() {
        this(createTransport());
    }

    public RmiServerProxy(RmiClientTransport transport) {
        this.transport = Objects.requireNonNull(transport, "transport cannot be null");
    }

    private static RmiClientTransport createTransport() {
        try {
            return new RmiClientTransport();
        } catch (RemoteException ex) {
            throw new IllegalStateException("Cannot create RMI client", ex);
        }
    }

    /**
     * Returns the underlying transport. Bootstrap code uses this to wire the
     * client-side event sink and to access RMI-specific lifecycle.
     */
    public RmiClientTransport getTransport() {
        return transport;
    }

    @Override
    public void setEventSink(ClientEventSink eventSink) {
        transport.setEventSink(eventSink);
    }

    @Override
    public void connect(String host, int port, String nickname) {
        transport.connect(host, port, nickname);
        setNickname(nickname);
    }

    @Override
    public void disconnect() {
        transport.disconnect();
    }

    @Override
    public TransportType getTransportType() {
        return TransportType.RMI;
    }

    @Override
    protected void submitLobby(NetworkRequest request) {
        transport.sendLobbyRequest(request);
    }

    @Override
    protected void submitRoom(RoomId roomId, NetworkRequest request) {
        transport.sendRoomRequest(roomId, request);
    }
}
