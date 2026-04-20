package it.polimi.ingsw.legacy.socket.client;


import it.polimi.ingsw.legacy.socket.server.VirtualViewSocket;
import it.polimi.ingsw.legacy.view.ClientModel;
import it.polimi.ingsw.legacy.view.ClientView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;


/**
 * CLIENT -- Gestisce la connessione al server
 *
 * - Si connette al server via socket
 * - implementa VirtualViewSocket per ricevere eventi
 * - avvia un thread per ascoltare gli eventi dal server
 * - Passa gli eventi al ClientModel
 * - Fornisce il SocketServerHandler per inviare comandi
 *
 * FLUSSO :
 * - Thread principale : gestisce l'interfaccia utente (CLI)
 * - Thread secondario : ascolta gli eventi del server
 *
 */

public class SocketClient implements VirtualViewSocket {

    private final BufferedReader input ;        // leggi testo dal socket --> input.readLine()
    private final SocketServerHandler output;   // scrivere sul socket verso server --> PrintWriter
    private final ClientModel model;            // gestisce lo stato del client + notifica view
    private final String nickname;


    public SocketClient(BufferedReader input, PrintWriter output, ClientModel model, String nickname) {
        this.input = input;
        this.output = new SocketServerHandler(output);  // collegamento già al socket
        this.model = model;
        this.nickname = nickname;
    }


    /**
     * Avvia il client :
     *
     * - Thread per ascoltare eventi dal server
     * - Thread per l'interfaccia utente (CLI)
     */

    public void run (){

        // THREAD SECONDARIO : ascoltare continuamente il server
        // creazione di un nuovo thread
        new Thread (()-> {
            try {
                runVirtualServer();
            }catch (IOException e ){
                System.err.println ("Erroew nella cominicazione con il server: " + e.getMessage());
            }
        }).start();

        // THREAD PRINCIPALE : avvia l'interfaccia utente
        runCli();
    }


    /**
     * Ascolta gli eventi del server ( thread separato)
     * Legge per riga dal socket e chiama i metodi di VirtualViewSocket
     */

    private void runVirtualServer() throws IOException {
        String line;
        while ((line = input.readLine()) != null) {
            System.out.println ("Ricevuto: " + line);

            // Protocollo di serializzazione : ogni evento invia direttamente il JSON
            // il server incia diretamente il JSON
            this.showUpdate(line); // invio al model
        }
    }

    /**
     * Interfaccia utente a linea di comando (CLI)
     */

    private void runCli() {

        System.out.println("Nickname: " + nickname);
        System.out.println("In attessa del inizio partita");

        while (true) {
            try {
                // mette in pausa il thread per 100 ms
                Thread.sleep (100);

                // se il thread viene interrota
            } catch (InterruptedException e) {
                break;
            }
        }
    }


    /**
     * IMPLEMENTAZIONE DI VIRTUALVIEWSOCKET
     * (ricezione eventi dal server )
     */
    @Override
    public void showUpdate(String jsonEvent) {
        // Passa l'evento al modello, che notificherà la View

        model.updateValue (jsonEvent);
    }

    @Override
    public void reportError (String details) {
        model.notifyError(details);
    }

    // restituisce il gestore per inviare comandi al server
    public SocketServerHandler getServerHandler() {
        return output;
    }


    // MAIN

    public static void main (String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 65535;
        String nickname = args.length > 2 ? args[2] : "Player";

        // apre connessione TCP
        Socket serverSocket = new Socket(host, port);

        // byte -> caratteri --> legge righe
        BufferedReader socketRx = new BufferedReader( new InputStreamReader(serverSocket.getInputStream()));
        // invio immediato
        PrintWriter socketTx = new PrintWriter(serverSocket.getOutputStream(), true);

        ClientModel model =  new ClientModel();

        // model --> notifica view
        ClientView view = new ClientView(nickname);
        model.registerObserver(view);

        SocketClient client = new SocketClient(socketRx, socketTx, model, nickname);
        client.run();

    }
}
