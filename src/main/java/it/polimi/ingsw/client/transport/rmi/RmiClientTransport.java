package it.polimi.ingsw.client.transport.rmi;

import it.polimi.ingsw.client.transport.ClientTransport;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.transport.HeartbeatPolicy;
import it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback;
import it.polimi.ingsw.shared.transport.rmi.RemoteServerApi;
import it.polimi.ingsw.shared.protocol.*;

import java.rmi.*;
import java.rmi.registry.*;
import java.rmi.server.UnicastRemoteObject;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * RMI client transport. Extends {@link java.rmi.server.UnicastRemoteObject}:
 * the server receives a stub and pushes events via {@link #onServerEvent}.
 *
 * <p>If callbacks fail behind NAT or with multiple NICs, override with
 * {@code -Djava.rmi.server.hostname=<client-IP>}.
 */
public class RmiClientTransport extends UnicastRemoteObject
        implements ClientTransport, RemoteClientCallback {

    private RemoteServerApi server;
    private volatile ClientEventSink eventSink;
    private volatile String nickname;


    // pool per eseguire i callback in modo asincrono
    private final ExecutorService callbackExecutor = Executors.newSingleThreadExecutor();

    // scheduler per eventuali heartbeat attivi (non necessario perché il server inizia il PING)
    // Tuttavia teniamo un timer per disconnetterci se non riceviamo PING entro 2 intervalli
    private final ScheduledExecutorService heartbeatReceiver = Executors.newSingleThreadScheduledExecutor();
    private final AtomicLong lastPingReceived = new AtomicLong(System.currentTimeMillis());
    /**
     * If we don't receive a PING from the server within this many ms,
     * declare the connection dead. Read from {@code hb.timeout.ms} in
     * {@code config.properties} so it stays in sync with the server-side
     * timeout configured for the same flow.
     */
    private static final long PING_TIMEOUT =
            ConfigLoader.getLong("hb.timeout.ms", 45_000);

    // Per evitare doppie disconnessioni e timeout falsi
    private final AtomicBoolean connected = new AtomicBoolean(false);

    public RmiClientTransport() throws RemoteException {
        super(); // export as remote object
        startHeartbeatReceiver ();
    }

    private void startHeartbeatReceiver() {
        if (!HeartbeatPolicy.isEnabled()) {
            System.err.println("[RMI Client] Heartbeat watcher disabled "
                    + "(hb.enabled=false in config.properties)");
            return;
        }
        heartbeatReceiver.scheduleAtFixedRate(() -> {
            // controllo se è ancora connesso il giocatore se è disconesso non lo ri-disconetto
            if (connected.get() && System.currentTimeMillis() - lastPingReceived.get() > PING_TIMEOUT) {
                System.err.println("[RMI Client] Heartbeat timeout: nessun PING dal server per " + PING_TIMEOUT + " ms");
                disconnect();
            }
        }, PING_TIMEOUT, PING_TIMEOUT, TimeUnit.MILLISECONDS);
    }


    // ── ClientTransport ───────────────────────────────────────────────

    @Override
    public synchronized boolean connect(String host, int port, String nickname) {
        if (connected.get()) return true;
        // Normalise at the boundary: every nickname leaving the client
        // over RMI matches the canonical form the server uses internally.
        String norm = IdentityNormalizer.normalizeNickname(nickname);
        try {
            Registry registry = LocateRegistry.getRegistry(host, port);
            this.server = (RemoteServerApi) registry.lookup("MesosServer");
        } catch (Exception e) {
            throw new IllegalStateException("Cannot reach RMI server at " + host + ":" + port
                    + " _  make sure the server is running.", e);
        }
        this.nickname = norm;
        try {
            server.registerClient(norm, this);
        } catch (RemoteException refused) {
            // Server refused the nickname (already in use): report it through
            // the standard error channel and tell the caller it was rejected.
            this.server = null;
            this.nickname = null;
            pushLobbyError(norm, refused.getMessage());
            return false;
        }
        lastPingReceived.set(System.currentTimeMillis());
        connected.set(true);
        System.out.println("[RMI Client] Connected to " + host + ":" + port + " as " + norm);
        return true;
    }

    @Override
    public synchronized void disconnect() {
        if (!connected.getAndSet(false)) return;

        String disconnectedNickname = nickname;
        try {
            if (server != null && nickname != null) server.unregisterClient(nickname); }
        catch (RemoteException ignored) {}
        server = null;
        nickname = null;
        callbackExecutor.shutdownNow();
        heartbeatReceiver.shutdownNow();
        System.out.println("[RMI Client] Disconnected from " + disconnectedNickname);
    }

    @Override
    public void sendLobbyRequest(NetworkRequest request) {
        Objects.requireNonNull(request);
        try { server.submitLobbyRequest(withNickname(request)); }
        catch (RemoteException ex) { pushError("Lobby request failed: " + ex.getMessage());
            disconnect(); }
    }

    @Override
    public void sendRoomRequest(RoomId roomId, NetworkRequest request) {
        Objects.requireNonNull(request);
        try { server.submitRoomRequest(roomId, withNickname(request)); }
        catch (RemoteException ex) { pushError("Room request failed: " + ex.getMessage());
            disconnect();}
    }

    @Override public void setEventSink(ClientEventSink sink) { this.eventSink = sink; }

    // ── RemoteClientCallback ───────────────────────────────────────────────

    @Override
    public void onServerEvent(NetworkEvent event) throws RemoteException {
        callbackExecutor.submit(() -> {
            ClientEventSink sink = this.eventSink;
            if (sink != null) {
                sink.pushEvent(event);
            }
        });
    }

    @Override
    public void onHeartbeatRequest() throws RemoteException {
        lastPingReceived.set(System.currentTimeMillis());
        if (server != null && nickname != null) {
            server.heartbeatPong(nickname);
        }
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

    private void pushLobbyError(String recipient, String message) {
        ClientEventSink sink = this.eventSink;
        if (sink != null)
            sink.pushEvent(new NetworkEvent("LOBBY_ERROR", recipient, null,
                    Map.of("message", message == null ? "Nickname already in use" : message)));
    }
}