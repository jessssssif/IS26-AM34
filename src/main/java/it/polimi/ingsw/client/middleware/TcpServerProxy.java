package it.polimi.ingsw.client.middleware;

import it.polimi.ingsw.client.transport.tcp.TcpClientTransport;
import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

import java.util.Objects;

/**
 * TCP implementation of {@link it.polimi.ingsw.shared.middleware.ServerProxy
 * ServerProxy}. Wraps a {@link TcpClientTransport} and delegates raw
 * envelope I/O to it, so the proxy itself only handles the
 * <em>middleware</em> concern: <strong>which method to call</strong>.
 */
public class TcpServerProxy extends AbstractServerProxy {

    private final TcpClientTransport transport;

    /**
     * Convenience constructor that builds a default
     * {@link TcpClientTransport} backed by a fresh {@link TcpMessageCodec}.
     */
    public TcpServerProxy() {
        this(new TcpClientTransport(new TcpMessageCodec()));
    }

    public TcpServerProxy(TcpClientTransport transport) {
        this.transport = Objects.requireNonNull(transport, "transport cannot be null");
    }

    /**
     * Returns the underlying transport. Bootstrap code uses this to wire the
     * client-side event sink (the {@code ClientEventRouter}).
     */
    public TcpClientTransport getTransport() {
        return transport;
    }

    /**
     * Forwards the event-sink registration to the underlying transport.
     * Provided so callers can deal exclusively with the proxy when wiring.
     */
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
        return TransportType.TCP;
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
