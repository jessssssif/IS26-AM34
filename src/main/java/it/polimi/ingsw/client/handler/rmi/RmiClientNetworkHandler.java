package it.polimi.ingsw.client.handler.rmi;

import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.shared.handler.rmi.RemoteClientCallback;
import it.polimi.ingsw.shared.handler.rmi.RemoteServerApi;
import it.polimi.ingsw.shared.protocol.*;

import java.rmi.*;
import java.rmi.registry.*;
import java.rmi.server.UnicastRemoteObject;
import java.util.Map;
import java.util.Objects;

/**
 * RMI client network handler.
 * <h3>Connection sequence</h3>
 * <ol>
 *   <li>Call {@link #connect} (or {@link #lookupAndConnect}) to locate the
 *       server in the RMI registry and export {@code this} as a remote
 *       object.</li>
 *   <li>Call {@link RemoteServerApi#registerClient} on the server so it has
 *       a stub to push events back to this client.</li>
 *   <li>Send commands via {@link #sendLobbyRequest} or
 *       {@link #sendRoomRequest}.</li>
 *   <li>Incoming events arrive on {@link #onServerEvent}, which forwards
 *       them to the registered {@link ClientEventSink}.</li>
 * </ol>
 */
public class RmiClientNetworkHandler extends UnicastRemoteObject
        implements ClientNetworkHandler, RemoteClientCallback {

    private RemoteServerApi      server;
    private volatile ClientEventSink eventSink;
    private volatile String          nickname;

    public RmiClientNetworkHandler() throws RemoteException {
        super(); // export as remote object
    }

    /**
     * Looks up the server in the RMI registry and registers this client.
     */
    public void lookupAndConnect(String host, int registryPort,
                                  String bindingName, String nickname)
            throws RemoteException {
        try {
            Registry registry = LocateRegistry.getRegistry(host, registryPort);
            this.server   = (RemoteServerApi) registry.lookup(bindingName);
            this.nickname = nickname;
            server.registerClient(nickname, this);
            System.out.println("[RmiClientNetworkHandler] Connected to "
                    + host + ":" + registryPort + " as " + nickname);
        } catch (NotBoundException ex) {
            throw new RemoteException("Server not found: " + bindingName, ex);
        }
    }

    // ── ClientNetworkHandler ───────────────────────────────────────────────

    @Override
    public void connect(String host, int port, String nickname) {
        try { lookupAndConnect(host, port, "MesosServer", nickname); }
        catch (RemoteException ex) { throw new IllegalStateException("RMI connect failed", ex); }
    }

    @Override
    public void disconnect() {
        try { if (server != null && nickname != null) server.unregisterClient(nickname); }
        catch (RemoteException ignored) {}
        server = null; nickname = null;
    }

    @Override
    public void sendLobbyRequest(NetworkRequest request) {
        Objects.requireNonNull(request);
        try { server.submitLobbyRequest(withNickname(request)); }
        catch (RemoteException ex) { pushError("Lobby request failed: " + ex.getMessage()); }
    }

    @Override
    public void sendRoomRequest(RoomId roomId, NetworkRequest request) {
        Objects.requireNonNull(request);
        try { server.submitRoomRequest(roomId, withNickname(request)); }
        catch (RemoteException ex) { pushError("Room request failed: " + ex.getMessage()); }
    }

    @Override public void setEventSink(ClientEventSink sink) { this.eventSink = sink; }
    @Override public TransportType getTransportType()        { return TransportType.RMI; }

    // ── RemoteClientCallback ───────────────────────────────────────────────

    @Override
    public void onServerEvent(NetworkEvent event) throws RemoteException {
        ClientEventSink sink = this.eventSink;
        if (sink != null) sink.pushEvent(event);
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private NetworkRequest withNickname(NetworkRequest req) {
        return req.nickname() != null ? req
                : new NetworkRequest(req.action(), nickname, req.roomId(), req.payload());
    }

    private void pushError(String message) {
        ClientEventSink sink = this.eventSink;
        if (sink != null)
            sink.pushEvent(new NetworkEvent("ERROR", nickname, null, Map.of("message", message)));
    }
}
