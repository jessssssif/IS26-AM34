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
 * the server receives a stub of {@code this} and pushes events via
 * {@link #onServerEvent}, and PINGs via {@link #onHeartbeatRequest}.
 *
 * <p>{@link #connect} performs the registration round trip described in
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;9 / the
 * {@code client.transport.rmi} package Javadoc: it looks up
 * {@link RemoteServerApi} in the registry, normalises the nickname, and
 * calls {@code registerClient}, which either succeeds or throws — giving
 * this transport's {@code connect} the same synchronous success/failure
 * contract as {@link it.polimi.ingsw.client.transport.tcp.TcpClientTransport#connect}.
 *
 * <p>This transport also runs its own heartbeat watchdog: if no PING arrives
 * within {@code hb.timeout.ms} (see {@link #PING_TIMEOUT}), it declares the
 * connection dead and disconnects locally, mirroring the server-side
 * {@link it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager} timeout
 * (&sect;8.1).
 *
 * <p>If callbacks fail behind NAT or with multiple NICs, override with
 * {@code -Djava.rmi.server.hostname=<client-IP>}.
 */
public class RmiClientTransport extends UnicastRemoteObject
        implements ClientTransport, RemoteClientCallback {

    private RemoteServerApi server;
    private volatile ClientEventSink eventSink;
    private volatile String nickname;


    // Pool to run server-pushed callbacks asynchronously.
    private final ExecutorService callbackExecutor = Executors.newSingleThreadExecutor();

    // Watchdog scheduler: the server initiates the PING, so this client
    // never needs to send one, but it still uses this timer to detect a
    // dead connection if no PING arrives within (about) two intervals.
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

    // Guards against double-disconnects and false timeouts once already disconnected.
    private final AtomicBoolean connected = new AtomicBoolean(false);

    /**
     * Exports this object as an RMI remote (via {@code UnicastRemoteObject}'s
     * constructor) so the server can later obtain a stub of it through
     * {@code registerClient}, and starts the heartbeat watchdog.
     *
     * @throws RemoteException if the export fails (e.g. RMI runtime not
     *                          initialised)
     */
    public RmiClientTransport() throws RemoteException {
        super(); // export as remote object
        startHeartbeatReceiver ();
    }

    /**
     * Schedules the periodic check that declares the connection dead if no
     * {@link #onHeartbeatRequest} PING has arrived within
     * {@link #PING_TIMEOUT}. No-op if {@link HeartbeatPolicy#isEnabled()} is
     * false (the timer is then never scheduled).
     */
    private void startHeartbeatReceiver() {
        if (!HeartbeatPolicy.isEnabled()) {
            System.err.println("[RMI Client] Heartbeat watcher disabled "
                    + "(hb.enabled=false in config.properties)");
            return;
        }
        heartbeatReceiver.scheduleAtFixedRate(() -> {
            // Only act while still connected, so an already-disconnected client doesn't disconnect again.
            if (connected.get() && System.currentTimeMillis() - lastPingReceived.get() > PING_TIMEOUT) {
                System.err.println("[RMI Client] Heartbeat timeout: no PING from server for " + PING_TIMEOUT + " ms");
                disconnect();
            }
        }, PING_TIMEOUT, PING_TIMEOUT, TimeUnit.MILLISECONDS);
    }


    // ── ClientTransport ───────────────────────────────────────────────

    /**
     * Looks up {@link RemoteServerApi} in the RMI registry at
     * {@code host:port}, normalises {@code nickname} via
     * {@link IdentityNormalizer#normalizeNickname(String)}, and registers
     * this object as the server's callback target via
     * {@code server.registerClient}.
     *
     * <p>Idempotent: returns {@code true} immediately if already connected.
     * If the server refuses the nickname (e.g. already in use, see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.2), a synthetic
     * {@code LOBBY_ERROR} event is pushed to the event sink and this method
     * returns {@code false} without leaving the transport connected.
     *
     * @param host     RMI registry host
     * @param port     RMI registry port
     * @param nickname desired nickname (normalised before use)
     * @return {@code true} if registration succeeded; {@code false} if the
     *         server rejected the nickname
     * @throws IllegalStateException if the registry/server cannot be reached
     */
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

    /**
     * Unregisters this client from the server (best-effort; RMI failures are
     * ignored since the connection is going away anyway), clears the
     * cached server stub and nickname, and shuts down the callback and
     * heartbeat executors. Idempotent: a second call is a no-op.
     */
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

    /**
     * Sends a lobby-scoped {@code request} via {@code server.submitLobbyRequest}
     * (stamping in this transport's nickname if absent, see
     * {@link #withNickname}). On {@link RemoteException} (server unreachable),
     * pushes a synthetic {@code "ERROR"} event to the event sink and
     * disconnects — the caller learns of the failure through the normal
     * {@code InfoListener.onError} channel rather than a thrown exception.
     *
     * @param request the lobby request to send; {@code nickname()} may be {@code null}
     */
    @Override
    public void sendLobbyRequest(NetworkRequest request) {
        Objects.requireNonNull(request);
        try { server.submitLobbyRequest(withNickname(request)); }
        catch (RemoteException ex) { pushError("Lobby request failed: " + ex.getMessage());
            disconnect(); }
    }

    /**
     * Sends a room-scoped {@code request} for {@code roomId} via
     * {@code server.submitRoomRequest}, with the same nickname-stamping and
     * failure handling as {@link #sendLobbyRequest}.
     *
     * @param roomId  target room
     * @param request the room request to send; {@code nickname()} may be {@code null}
     */
    @Override
    public void sendRoomRequest(RoomId roomId, NetworkRequest request) {
        Objects.requireNonNull(request);
        try { server.submitRoomRequest(roomId, withNickname(request)); }
        catch (RemoteException ex) { pushError("Room request failed: " + ex.getMessage());
            disconnect();}
    }

    /**
     * Registers the sink that receives inbound {@link NetworkEvent}s pushed
     * via {@link #onServerEvent}. Normally the
     * {@link it.polimi.ingsw.client.transport.ClientEventRouter}.
     */
    @Override public void setEventSink(ClientEventSink sink) { this.eventSink = sink; }

    // ── RemoteClientCallback ───────────────────────────────────────────────

    /**
     * RMI callback invoked by the server to push an event to this client.
     * Forwards {@code event} to the registered {@link ClientEventSink}
     * asynchronously on {@link #callbackExecutor}, so the server's RMI call
     * returns immediately and is not blocked by client-side processing.
     *
     * @param event the event pushed by the server
     */
    @Override
    public void onServerEvent(NetworkEvent event) throws RemoteException {
        callbackExecutor.submit(() -> {
            ClientEventSink sink = this.eventSink;
            if (sink != null) {
                sink.pushEvent(event);
            }
        });
    }

    /**
     * RMI callback invoked by the server's
     * {@link it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager} to
     * PING this client. Records the receipt time (resetting the
     * {@link #PING_TIMEOUT} watchdog) and replies with
     * {@code server.heartbeatPong}.
     */
    @Override
    public void onHeartbeatRequest() throws RemoteException {
        lastPingReceived.set(System.currentTimeMillis());
        if (server != null && nickname != null) {
            server.heartbeatPong(nickname);
        }
    }
    // ── Helpers ────────────────────────────────────────────────────────────

    /**
     * Returns {@code req} unchanged if it already carries a nickname,
     * otherwise returns a copy with this transport's nickname filled in.
     * Used so callers building requests don't need to know the connection's
     * identity.
     */
    private NetworkRequest withNickname(NetworkRequest req) {
        return req.nickname() != null ? req
                : new NetworkRequest(req.action(), nickname, req.roomId(), req.payload());
    }

    /**
     * Pushes a synthetic {@code "ERROR"} event addressed to this client's
     * nickname, used to report transport-level failures (e.g. RMI calls
     * throwing {@link RemoteException}) through the same channel as
     * server-originated errors.
     */
    private void pushError(String message) {
        ClientEventSink sink = this.eventSink;
        if (sink != null)
            sink.pushEvent(new NetworkEvent("ERROR", nickname, null, Map.of("message", message)));
    }

    /**
     * Pushes a synthetic {@code "LOBBY_ERROR"} event addressed to
     * {@code recipient}, used by {@link #connect} when the server refuses a
     * {@code registerClient} call (e.g. duplicate nickname). Falls back to a
     * generic "Nickname already in use" message if the server did not supply
     * one.
     */
    private void pushLobbyError(String recipient, String message) {
        ClientEventSink sink = this.eventSink;
        if (sink != null)
            sink.pushEvent(new NetworkEvent("LOBBY_ERROR", recipient, null,
                    Map.of("message", message == null ? "Nickname already in use" : message)));
    }
}