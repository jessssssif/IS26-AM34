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
     * Gestione centralizzato dell'heartbeat per RMI.
     * <p>
     * Invia periodicamente un PING a ogni client registrato e
     * chiama un callback di timeout se il client non risponde.
     * <p>
     * Il manager non conosce direttamente la lista dei client,
     * la riceve tramite una funzione lambda (pattern pull).
     * In {@code RmiServerTransport} implementiamo il metodo
     * {@code getCurrentsClientMap()}.
     */


    public class RmiHeartbeatManager {

        private static final long PING_INTERVAL = ConfigLoader.getLong("hb.ping.ms", 15_000);
        private static final long PONG_TIMEOUT = ConfigLoader.getLong("hb.timeout.ms", 30_000);

        private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

        private final Map<String, RemoteClientCallback> clients;
        private final Map<String, Long> lastPongTime = new ConcurrentHashMap<>();
        private final Consumer<String> onTimeout;

        public RmiHeartbeatManager(Map<String, RemoteClientCallback> clients, Consumer<String> onTimeout) {
            this.clients = clients;
            this.onTimeout = onTimeout;
            startHeartbeat();
        }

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

                    //1.Manda sempre il ping
                    try {
                        callback.onHeartbeatRequest();
                    } catch (RemoteException e) {
                        handleTimeout(nick);
                        continue;
                    }

                    //2. controlla il timeout
                    Long last = lastPongTime.get(nick);
                    if (last == null || (now - last) > PONG_TIMEOUT) {
                        handleTimeout(nick);
                    }
                }

            }, PING_INTERVAL, PING_INTERVAL, TimeUnit.MILLISECONDS);
        }

        private void handleTimeout(String nick) {
            // evita timeout multipli
            if (lastPongTime.remove(nick) != null) {
                onTimeout.accept(nick);
            }
        }

        public void recordPong(String nickname) {
            lastPongTime.put(nickname, System.currentTimeMillis());
        }

        public void onClientRegister(String nickname) {
            lastPongTime.put(nickname, System.currentTimeMillis());
        }

        public void onClientUnregister(String nickname) {
            lastPongTime.remove(nickname);
        }

        public void shutdown() {
            scheduler.shutdown();
        }
    }


