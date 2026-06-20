package it.polimi.ingsw.shared.transport.rmi;

import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.transport.HeartbeatPolicy;

import java.rmi.RemoteException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

    /**
     * Centralised RMI heartbeat: periodic PING to each registered
     * client; timeout callback if no PONG. The current client list is
     * provided as a lambda (pull pattern from RmiServerTransport).
     */
    public class RmiHeartbeatManager {

        // Read at construction time (not as static finals) so that tests
        // can override config before creating an instance.
        private final long PING_INTERVAL;
        private final long PONG_TIMEOUT;

        private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

        private final Map<String, RemoteClientCallback> clients;
        private final Map<String, Long> lastPongTime = new ConcurrentHashMap<>();
        private final Consumer<String> onTimeout;

        /**
         * Creates the manager and immediately starts the periodic
         * heartbeat (unless disabled via {@link HeartbeatPolicy}).
         *
         * @param clients   live view of registered clients, keyed by
         *                  normalised nickname; read on every tick so newly
         *                  registered/unregistered clients are picked up
         *                  without re-registration (pull pattern from
         *                  {@code RmiServerTransport})
         * @param onTimeout callback invoked with a client's nickname when
         *                  that client misses its PONG deadline or a PING
         *                  fails with {@link RemoteException}; feeds into
         *                  {@code ConnectionLifecycleHandler.onConnectionLost}
         */
        public RmiHeartbeatManager(Map<String, RemoteClientCallback> clients, Consumer<String> onTimeout) {
            this.PING_INTERVAL = ConfigLoader.getLong("hb.ping.ms", 15_000);
            this.PONG_TIMEOUT = ConfigLoader.getLong("hb.timeout.ms", 30_000);
            this.clients = clients;
            this.onTimeout = onTimeout;
            startHeartbeat();
        }

        /**
         * Schedules the recurring PING/timeout-check task at
         * {@code hb.ping.ms} intervals, or logs and does nothing if
         * {@link HeartbeatPolicy#isEnabled()} is {@code false}.
         *
         * <p>Each tick, for every registered client: (1) always sends a
         * PING via {@link RemoteClientCallback#onHeartbeatRequest()} — a
         * {@link RemoteException} here is treated as an immediate timeout;
         * (2) otherwise checks whether the client's last recorded PONG is
         * older than {@code hb.timeout.ms}, and if so treats it as a
         * timeout too.
         */
        private void startHeartbeat() {
            if (!HeartbeatPolicy.isEnabled()) {
                System.err.println("[Heartbeat] RMI heartbeat disabled "
                        + "(hb.enabled=false in config.properties)");
                return;
            }
            scheduler.scheduleAtFixedRate(() -> {

                long now = System.currentTimeMillis();

                for (Map.Entry<String, RemoteClientCallback> entry : clients.entrySet()) {
                    String nick = entry.getKey();
                    RemoteClientCallback callback = entry.getValue();

                    // 1. Always send the PING first.
                    try {
                        callback.onHeartbeatRequest();
                    } catch (RemoteException e) {
                        handleTimeout(nick);
                        continue;
                    }

                    // 2. Check whether the PONG deadline has passed.
                    Long last = lastPongTime.get(nick);
                    if (last == null || (now - last) > PONG_TIMEOUT) {
                        handleTimeout(nick);
                    }
                }

            }, PING_INTERVAL, PING_INTERVAL, TimeUnit.MILLISECONDS);
        }

        /**
         * Fires {@code onTimeout} for {@code nick}, guarded so a client can
         * only time out once: removing the (now-stale) pong-time entry is
         * the guard, since a client only gets a fresh entry back via
         * {@link #recordPong(String)} or {@link #onClientRegister(String)}.
         *
         * @param nick the normalised nickname of the timed-out client
         */
        private void handleTimeout(String nick) {
            // avoid firing the timeout callback more than once per client
            if (lastPongTime.remove(nick) != null) {
                onTimeout.accept(nick);
            }
        }

        /**
         * Records a PONG from {@code nickname}, resetting its timeout
         * window. Called when {@link RemoteServerApi#heartbeatPong(String)}
         * is received.
         *
         * @param nickname the responding client's normalised nickname
         */
        public void recordPong(String nickname) {
            lastPongTime.put(nickname, System.currentTimeMillis());
        }

        /**
         * Seeds a fresh timeout window for a newly registered client, as if
         * it had just sent a PONG. Without this, a client registered
         * mid-cycle could be immediately flagged as timed out before its
         * first real PONG arrives.
         *
         * @param nickname the newly registered client's normalised nickname
         */
        public void onClientRegister(String nickname) {
            lastPongTime.put(nickname, System.currentTimeMillis());
        }

        /**
         * Stops tracking {@code nickname}, e.g. on graceful disconnect, so
         * it is no longer pinged or checked for timeout.
         *
         * @param nickname the disconnecting client's normalised nickname
         */
        public void onClientUnregister(String nickname) {
            lastPongTime.remove(nickname);
        }

        /**
         * Stops the periodic heartbeat task. Called when the server
         * transport shuts down.
         */
        public void shutdown() {
            scheduler.shutdown();
        }
    }
