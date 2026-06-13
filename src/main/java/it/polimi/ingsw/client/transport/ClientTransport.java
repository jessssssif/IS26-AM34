package it.polimi.ingsw.client.transport;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;

/**
 * Transport-agnostic client-side network handler contract.
 *
 * <p>Implemented symmetrically by
 * {@code it.polimi.ingsw.client.transport.rmi.RmiClientTransport} and
 * {@code it.polimi.ingsw.client.transport.tcp.TcpClientTransport} (see
 * {@code docs/NETWORK_ARCHITECTURE.md} for the wire-protocol details both
 * implementations honour). {@link it.polimi.ingsw.client.middleware.ServerProxyImpl}
 * is the sole caller: it validates each outgoing command, builds a
 * {@link NetworkRequest}, and delegates to {@link #sendLobbyRequest} or
 * {@link #sendRoomRequest} depending on whether the action targets the
 * lobby or an in-progress room/match.
 */
public interface ClientTransport {

    /**
     * Establishes the connection to the server and performs the initial
     * handshake (registration round trip — see each implementation's
     * Javadoc for the transport-specific details).
     *
     * @param host     server hostname or IP address
     * @param port     server port
     * @param nickname this client's chosen nickname, used for identity
     *                 registration and duplicate-nickname checks
     * @return {@code true} if the connection and handshake succeeded,
     *         {@code false} otherwise
     */
    boolean connect(String host, int port, String nickname);

    /** Closes the connection and releases any transport-specific resources (sockets, RMI exports, heartbeat threads). */
    void disconnect();

    /**
     * Sends a lobby-scoped request (not tied to a specific room), e.g.
     * {@code LIST_OPEN_ROOMS} or {@code CREATE_ROOM}.
     *
     * @param request the request to send
     */
    void sendLobbyRequest(NetworkRequest request);

    /**
     * Sends a request scoped to an existing room/match (e.g. ready/start/
     * in-game actions, or {@code RECONNECT}).
     *
     * @param roomId  the target room
     * @param request the request to send
     */
    void sendRoomRequest(RoomId roomId, NetworkRequest request);

    /**
     * Registers the sink that receives every inbound {@link
     * it.polimi.ingsw.shared.protocol.NetworkEvent} from the server, typically
     * an instance routing to {@link ClientEventRouter#dispatchEvent}.
     *
     * @param eventSink the callback invoked for each inbound event
     */
    void setEventSink(ClientEventSink eventSink);
}
