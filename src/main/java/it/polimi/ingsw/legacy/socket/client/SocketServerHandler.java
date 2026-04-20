package it.polimi.ingsw.legacy.socket.client;

import it.polimi.ingsw.legacy.socket.server.VirtualViewSocket;

import java.io.BufferedReader;
import java.io.PrintWriter;

/**
 * GESTISCE DEI COMANDI VERSO IL SERVER
 *
 * - Implemanta l'interfaccia VirtualServerSocket.
 * - Ogni metodo costruisce un messaggio JSON e lo invia al server via socket
 *
 * PROTOCOLLO DI COMUNICAZIONE :
 * - Ogni comando è una Stringa JSON su una riga
 * - Il server legge riga per riga e deserializza
 *
 */


public class SocketServerHandler implements VirtualServerSocket {

    private final PrintWriter output; // scrive testo su uno stram (socket -> server)

    public SocketServerHandler(PrintWriter output) {
        this.output = output;
    }


    // IMPLEMENTAZIONE INTERFACCE

    @Override
    public void chooseColor(String nickname, String color) {

        String json = String.format(
                "{\"command\":\"COLOR_CHOICE\",\"nickname\":\"%s\",\"color\":\"%s\"}",
                nickname, color
        );

        // scrive testo + aggiunta automaticamente \n (nuova riga)
        output.println(json);
        // forza invio
        output.flush();

    }

    @Override
    public void placeTotem(String nickname, int tileIndex) {

        String json = String.format(
                "{\"command\":\"PLACE_TOTEM\",\"nickname\":\"%s\",\"tileIndex\":%d}",
                nickname, tileIndex
        );
        output.println(json);
        output.flush();

    }

    @Override
    public void pickCard(String nickname, String cardName, String cardType, boolean fromUpperRow) {

        String json = String.format(
                "{\"command\":\"PICK_CARD\",\"nickname\":\"%s\",\"cardType\":\"%s\",\"cardName\":\"%s\",\"fromUpperRow\":%s}",
                nickname, cardType, cardName, fromUpperRow
        );
        output.println(json);
        output.flush();

    }

    @Override
    public void extraCardPick(String nickname, String cardName, String cardType) {

        String json = String.format(
                "{\"command\":\"EXTRA_CARD_PICK\",\"nickname\":\"%s\",\"cardType\":\"%s\",\"cardName\":\"%s\"}",
                nickname, cardType, cardName
        );
        output.println(json);
        output.flush();


    }


    @Override
    public void endTurn(String nickname) {

        String json = String.format(
                "{\"command\":\"END_TURN\",\"nickname\":\"%s\"}",
                nickname
        );
        output.println(json);
        output.flush();

    }

    @Override
    public void startGame(String nickname, int playerCount) {

        // TODO controlla

        String json = String.format(
                "{\"command\":\"START_GAME\",\"nickname\":\"%s\",\"playerCount\":%d}",
                nickname, playerCount
        );

        output.println(json);
        output.flush();


    }

}
