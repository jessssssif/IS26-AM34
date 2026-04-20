package it.polimi.ingsw.legacy.socket.server;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SERVER TCP
 *
 * RESPONSABILITÀ:
 * 1. Apre un ServerSocket sulla porta specificata
 * 2. Accetta connessioni dai client
 * 3. Per ogni client, crea un SocketClientHandler in un nuovo thread
 * 4. Quando ci sono abbastanza giocatori, avvia la partita
 * 5. Gestisce il broadcast degli eventi a tutti i client
 */


public class SocketServer {

    private final ServerSocket listenSocket;                                // SERVER in ascolto
    private GameStateController gameController;
    private final List<SocketClientHandler> clients = new ArrayList<>();    // lista di tutti i connessi
    private final Map<String, SocketClientHandler> clientMap = new ConcurrentHashMap<>();   // invia messagi a uno specifico client
    private boolean gameStarted = false;


    private SocketClientHandler host = null;
    private int expectedPlayers = 0;

    public SocketServer(ServerSocket listenSocket) {
        this.listenSocket = listenSocket;
    }

    /**
     * Avvia il server e accetta connessioni
     */

    // loop principale del server

    // TODO IL PRIMO GOCATORE NELLA STANZA DECIDE DI INIZIARE LA PARTITA --> controllare
    private void runServer() throws IOException {
        System.out.println(" Server in ascolto sulla porta " + listenSocket.getLocalPort());

        Socket clientSocket ;

        // blocca thread finche si connette i client
        while (!gameStarted && (clientSocket = this.listenSocket.accept()) != null) {
            System.out.println(" Nuovo client connesso da " + clientSocket.getInetAddress());

            // Crea stream di I/O per questo client
            BufferedReader socketRx = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            PrintWriter socketTx = new PrintWriter(clientSocket.getOutputStream(), true);

            // Crea l'handler per questo client
            SocketClientHandler handler = new SocketClientHandler(this, socketRx, socketTx);

            synchronized (this.clients) {
                clients.add(handler);
            }

/**
 * Il primo giocatore diventa host decide di quente persone è la partita
 * Da inizio alla partita quando i client sono pronti
 */

            // Primo giocatore diventa host
            if (host == null) {
                host = handler;
                System.out.println ("Host assegnato");
                host.showUpdate ("{\"event\":\"YOU_ARE_HOST\"}");
            }

            // Avvia un thread per ogni client (thread)
            new Thread(() -> {
                try {
                    handler.runVirtualView();
                } catch (IOException e) {
                    System.err.println("Errore nel client handler: " + e.getMessage());
                    removeClient(handler);
                }
            }).start();

            System.out.println(" Giocatori attuali: " + clients.size());

            //  TODO inizio partita se ho sufficente num di giocatori ed il primo schiaccia inizio partita
            // GIà implementata va da controllare il ciclo completo


        }
    }



    public synchronized void startGameRequest(String nickname, int playerCount) {

        // TODO CONTROLLA
        //Solo host può avviare
        if (host == null || !host.getNickname().equals(nickname)) {
            sendToClient(nickname,
                    "{\"event\":\"ERROR\",\"message\":\"Solo l'host può avviare la partita\"}");
            return;
        }

        if (playerCount < 2) {
            sendToClient(nickname,
                    "{\"event\":\"ERROR\",\"message\":\"Minimo 2 giocatori\"}");
            return;
        }

        this.expectedPlayers = playerCount;

        broadcastUpdate("{\"event\":\"WAITING_PLAYERS\",\"expected\":" + playerCount + "}");
    }

    private void checkStartCondition() {
        // TODO Controlla
        if (!gameStarted && expectedPlayers > 0 && clients.size() == expectedPlayers) {
            startGame();
        }
    }

    /**
     * Avvia la partita
     */
    private void startGame() {
        gameStarted = true;
        int playerCount = clients.size();

        System.out.println("\n=== AVVIO PARTITA ===");
        System.out.println("Numero giocatori: " + playerCount);

        // 1. Prepara il gioco con PreparationController
        PreparationController preparation = new PreparationController(playerCount);
        PreparationController.GameSetup setup = preparation.prepare();

        Dashboard dashboard = setup.dashboard;
        List<Player> players = setup.players;

        // 2. Associa ogni client a un giocatore
        for (int i = 0; i < clients.size(); i++) {
            String nickname = "Player" + (i + 1);
            players.get(i).setNickname(nickname);
            clients.get(i).setPlayer(players.get(i));
            clients.get(i).setNickname(nickname);
            clientMap.put(nickname, clients.get(i));
        }

        // 3. Crea l'EventHandler TCP che invia ai client
        EventHandler serverEventHandler = new TCPServerEventHandler(clients, clientMap);

        // 4. Crea GameStateController
        gameController = new GameStateController(players, dashboard, serverEventHandler);

        // 5. Notifica a tutti i client che la partita è pronta
        broadcastUpdate("{\"event\":\"GAME_PREPARED\",\"playerCount\":" + playerCount + "}");

        // 6. Chiede ai client di scegliere il colore
        for (SocketClientHandler client : clients) {
            client.showUpdate("{\"event\":\"CHOOSE_COLOR\",\"availableColors\":[\"RED\",\"BLUE\",\"BLACK\",\"YELLOW\",\"WHITE\"]}");
        }
    }

    /**
     * Invia un evento a TUTTI i client (broadcast)
     */
    public void broadcastUpdate(String jsonEvent) {
        synchronized (this.clients) {
            for (SocketClientHandler client : this.clients) {
                client.showUpdate(jsonEvent);
            }
        }
    }

    /**
     * Invia un evento a TUTTI i client ECCETTO uno
     */
    public void broadcastUpdateExcept(String nickname, String jsonEvent) {
        synchronized (this.clients) {
            for (SocketClientHandler client : this.clients) {
                if (!client.getNickname().equals(nickname)) {
                    client.showUpdate(jsonEvent);
                }
            }
        }
    }

    /**
     * Invia un evento a un singolo client (unicast)
     */
    public void sendToClient(String nickname, String jsonEvent) {
        SocketClientHandler client = clientMap.get(nickname);
        if (client != null) {
            client.showUpdate(jsonEvent);
        }
    }

    public GameStateController getGameController() {return gameController;}
    public void removeClient(SocketClientHandler client) {
        synchronized (clients) {
            clients.remove(client);
            clientMap.remove(client.getNickname());
        }
        System.out.println(" Giocatore rimossi. Giocatore rimasti:  " + clients.size());
    }



    //MAIN
    public static void main (String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 8080;

        ServerSocket listenerSocket = new ServerSocket(port);

        System.out.println("Server avviato su: " + host + ":" + port);
        new SocketServer(listenerSocket).runServer();
    }

}
