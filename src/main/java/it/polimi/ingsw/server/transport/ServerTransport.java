package it.polimi.ingsw.server.transport;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

/**
 * Common contract implemented by every concrete transport
 * ({@code TcpServerTransport}, {@code RmiServerTransport}): start/stop the
 * transport, register/unregister client connections, and dispatch incoming
 * lobby- and room-scoped requests.
 *
 * <p>This interface is the transport-agnostic boundary referenced
 * throughout {@code docs/NETWORK_ARCHITECTURE.md} &sect;1: callers (e.g.
 * {@code ServerMain}) wire up a transport without needing to know whether it
 * is backed by raw sockets or RMI.
 */
public interface ServerTransport {

    /**
     * Starts accepting client connections.
     *
     * @param portOrRegistryPort the TCP listen port, or the RMI registry
     *                            port, depending on the implementation
     */
    void start(int portOrRegistryPort);

    /** Stops accepting new connections and releases any resources held by the transport. */
    void stop();

    /**
     * Registers a newly-accepted client connection so the server can push
     * {@link it.polimi.ingsw.shared.protocol.NetworkEvent}s to it.
     *
     * @param connectionId  unique id for this connection
     * @param nickname      the client's nickname if already known at
     *                       registration time, or {@code null} if it will be
     *                       bound later from the client's first request
     * @param eventSink     sink used to push events to this connection
     * @param transportType TCP or RMI, recorded for diagnostics
     */
    void registerClient(
            ConnectionId connectionId,
            String nickname,
            ClientEventSink eventSink,
            TransportType transportType
    );

    /**
     * Removes a connection's registration, e.g. after a disconnect.
     *
     * @param connectionId the connection to remove
     */
    void unregisterClient(ConnectionId connectionId);

    /**
     * Dispatches a lobby-scoped request (an {@link it.polimi.ingsw.shared.protocol.Action} with
     * {@code scope == LOBBY}, e.g. {@code CREATE_ROOM}, {@code LIST_OPEN_ROOMS}).
     *
     * @param connectionId the requesting connection
     * @param request      the decoded request envelope
     */
    void handleLobbyRequest(ConnectionId connectionId, NetworkRequest request);

    /**
     * Dispatches a room-scoped (in-match) request (an {@link it.polimi.ingsw.shared.protocol.Action} with
     * {@code scope == MATCH}, e.g. {@code PICK_CARD}, {@code END_TURN}).
     *
     * @param connectionId the requesting connection
     * @param roomId       the room the request targets
     * @param request      the decoded request envelope
     */
    void handleRoomRequest(ConnectionId connectionId, RoomId roomId, NetworkRequest request);
}

