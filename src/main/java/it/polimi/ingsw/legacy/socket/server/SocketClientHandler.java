package it.polimi.ingsw.legacy.socket.server;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.legacy.socket.client.TCPClientEventHandler;
import it.polimi.ingsw.game.utility.json.JSONManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * GESTORE DI UN SINGOLO CLIENT TCP
 *
 * RESPONSABILITÀ:
 * Gestisce la comunicazione con un singolo client.
 * 1. Implementa VirtualViewSocket per inviare eventi al client
 * 2. Legge i comandi JSON dal client e li processa
 * 3. Deserializza i comandi e chiama i metodi del GameStateController
 * 4. Gestisce la disconnessione
 */

// riceve comandi dal client e li passa al server
public class SocketClientHandler implements VirtualViewSocket{

    private final SocketServer server;  // server principale
    private final BufferedReader input;
    private final PrintWriter output;
    private Player player;
    private String nickname;
    private JSONManager jsonManager;


    public SocketClientHandler(SocketServer server, BufferedReader input, PrintWriter output) {
        this.server = server;
        this.input = input;
        this.output = output;
    }

    public void setPlayer(Player player) {
        this.player = player;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
        if (player != null) {
            player.setNickname(nickname);
        }
    }

    public String getNickname() {
        return nickname;
    }




    /**
     * Thread principale: legge i comandi dal client
     */
    public void runVirtualView() throws IOException {
        // Crea JSONManager per deserializzare i comandi
        jsonManager = new JSONManager(
                server.getGameController(), null,   // dashboard sarà settato dopo
                new TCPClientEventHandler(this)  // per risposte unicast
        );

        String line;

        // loop di lettura
        while ((line = input.readLine()) != null) {
            System.out.println("[ RECV " + nickname + "] " + line);

            // Deserializza e processa il comando
            jsonManager.deserialize(line);
        }
    }

    // =========================================================================
    // IMPLEMENTAZIONE DI VirtualViewSocket (invio eventi al client)
    // =========================================================================

    @Override
    public void showUpdate(String jsonEvent) {
        output.println(jsonEvent);
        output.flush();
        System.out.println("[ SEND " + nickname + "] " + jsonEvent);
    }

    @Override
    public void reportError(String details) {
        String json = "{\"event\":\"ERROR\",\"message\":\"" + details + "\"}";
        output.println(json);
        output.flush();
    }

}
