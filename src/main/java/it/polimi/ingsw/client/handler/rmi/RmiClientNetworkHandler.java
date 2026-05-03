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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * RMI client network handler.
 *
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
 *
 * <h3>Callback stub and RMI hostname</h3>
 * This class extends {@link java.rmi.server.UnicastRemoteObject}, so it is
 * exported as a remote object when constructed. The server receives a stub for
 * this callback and uses it to push game events back to the client. For that
 * reverse call to succeed, the stub must contain the client's actual IP address
 * — not {@code 127.0.0.1}. On a typical LAN the JVM's default interface
 * detection is correct. If the client is behind NAT or has multiple interfaces
 * and callbacks are not arriving, set the {@code java.rmi.server.hostname}
 * system property to the client's LAN IP before launching:
 * <pre>
 *   java -Djava.rmi.server.hostname=&lt;client-IP&gt; -jar mesos.jar --rmi ...
 * </pre>
 */
public class RmiClientNetworkHandler extends UnicastRemoteObject
        implements ClientNetworkHandler, RemoteClientCallback {

    private RemoteServerApi      server;
    private volatile ClientEventSink eventSink;
    private volatile String          nickname;


    // pool per eseguire i callback in modo asincrono
    private final ExecutorService callbackExecutor = Executors.newSingleThreadExecutor();

    // scheduler per eventuali heartbeat attivi (non necessario perché il server inizia il PING)
    // Tuttavia teniamo un timer per disconnetterci se non riceviamo PING entro 2 intervalli
    private final ScheduledExecutorService heartbeatReceiver = Executors.newSingleThreadScheduledExecutor();
    private final AtomicLong lastPingReceived = new AtomicLong(System.currentTimeMillis());
    private static final long PING_TIMEOUT = 45_000; // 45 secondi senza PING → disconnessione

    // Per evitare doppie disconnessioni e timeout falsi
    private final AtomicBoolean connected = new AtomicBoolean(false);

    public RmiClientNetworkHandler() throws RemoteException {
        super(); // export as remote object
        startHeartbeatReceiver ();
    }

    private void startHeartbeatReceiver() {
        heartbeatReceiver.scheduleAtFixedRate(() -> {
            // controllo se è ancora connesso il giocatore se è disconesso non lo ri-disconetto
            if (connected.get() && System.currentTimeMillis() - lastPingReceived.get() > PING_TIMEOUT) {
                System.err.println("[RMI Client] Heartbeat timeout: nessun PING dal server per " + PING_TIMEOUT + " ms");
                disconnect();
            }
        }, PING_TIMEOUT, PING_TIMEOUT, TimeUnit.MILLISECONDS);
    }


    // ── ClientNetworkHandler ───────────────────────────────────────────────

    @Override
    public synchronized void connect(String host, int port, String nickname) {
        // evita doppie connessioni
        if (connected.get()) return;
        try {
            Registry registry = LocateRegistry.getRegistry(host, port);
            this.server = (RemoteServerApi) registry.lookup("MesosServer");
            this.nickname = nickname;
            server.registerClient(nickname, this);
            // reset heartbeat al momento della connessione
            lastPingReceived.set(System.currentTimeMillis());
            connected.set(true);
            System.out.println("[RMI Client] Connected to " + host + ":" + port + " as " + nickname);
        } catch (Exception e) {
            throw new IllegalStateException("RMI connect failed", e);
        }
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
    @Override public TransportType getTransportType()        { return TransportType.RMI; }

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
}
