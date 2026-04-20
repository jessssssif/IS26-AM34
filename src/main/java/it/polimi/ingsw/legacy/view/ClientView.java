package it.polimi.ingsw.legacy.view;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.legacy.socket.client.SocketServerHandler;

import java.util.Scanner;

/**
     * CLIENT VIEW - Interfaccia utente
     *
     * RESPONSABILITÀ:
     * 1. Implementa ModelObserver per ricevere aggiornamenti dal ClientModel
     * 2. Mostra lo stato del gioco all'utente
     * 3. Riceve input dall'utente e invia comandi tramite SocketServerHandler
     */
    public class ClientView implements ModelObserver {

        private final String nickname;
        private SocketServerHandler serverHandler;
        private final ObjectMapper mapper = new ObjectMapper();
        private final Scanner scanner;

        // Stato della view
        private boolean myTurn = false;

        public ClientView(String nickname) {
            this.nickname = nickname;
            this.scanner = new Scanner(System.in);
        }

        public void setServerHandler(SocketServerHandler serverHandler) {
            this.serverHandler = serverHandler;
        }

        @Override
        public void onValueUpdate(String jsonEvent) {
            try {
                JsonNode node = mapper.readTree(jsonEvent);
                String event = node.get("event").asText();

                switch (event) {
                    case "GAME_PREPARED":
                        System.out.println("\n=== PARTITA PREPARATA ===");
                        System.out.println("Numero giocatori: " + node.get("playerCount").asInt());
                        break;

                    case "CHOOSE_COLOR":
                        System.out.println("\n=== SCEGLI IL TUO COLORE ===");
                        System.out.print("Inserisci il colore (RED, BLUE, BLACK, YELLOW, WHITE): ");
                        String color = scanner.nextLine().toUpperCase();
                        serverHandler.chooseColor(nickname, color);
                        break;

                    case "COLOR_ASSIGNED":
                        System.out.println(" Colore assegnato: " + node.get("color").asText());
                        break;

                    case "GAME_STARTED":
                        System.out.println(" \n PARTITA INIZIATA! ");
                        break;

                    case "YOUR_TURN":
                        myTurn = true;
                        System.out.println(" \n È IL TUO TURNO!");
                        showMenu();
                        break;

                    case "PLACE_YOUR_TOTEM":
                        System.out.println("\n POSIZIONA IL TUO TOTEM ");
                        System.out.print("Scegli una tessera (0=A, 1=B, 2=C, 3=D, 4=E): ");
                        int tileIndex = scanner.nextInt();
                        scanner.nextLine();
                        serverHandler.placeTotem(nickname, tileIndex);
                        break;

                    case "FOOD_CHANGED":
                        if (node.has("recipient") && node.get("recipient").asText().equals(nickname)) {
                            System.out.println(" Il tuo cibo è ora: " + node.get("food").asInt());
                        }
                        break;

                    case "CHARACTER_ADDED":
                        String recipient = node.get("recipient").asText();
                        String card = node.get("card").asText();
                        if (recipient.equals(nickname)) {
                            System.out.println(" Hai pescato un personaggio: " + card);
                        } else {
                            System.out.println( recipient + " ha pescato: " + card);
                        }
                        break;

                    case "GAME_ENDED":
                        System.out.println("\n GIOCO TERMINATO! ");
                        System.out.println("Punteggi finali: " + node.get("scores"));
                        System.exit(0);
                        break;

                    case "ERROR":
                        System.err.println("ERRORE: " + node.get("message").asText());
                        break;

                    default:
                        System.out.println("[Evento] " + event);
                }
            } catch (Exception e) {
                System.err.println("Errore nel processare l'evento: " + e.getMessage());
            }
        }

        @Override
        public void onError(String message) {
            System.err.println("  " +
                    "ERRORE: " + message);
        }

        private void showMenu() {
            System.out.println("\n AZIONI DISPONIBILI:");
            System.out.println("  1. Pesca carta dalla riga superiore");
            System.out.println("  2. Pesca carta dalla riga inferiore");
            System.out.println("  3. Termina turno");
            System.out.print("\nScegli: ");

            int choice = scanner.nextInt();
            scanner.nextLine();

            switch (choice) {
                case 1:
                    System.out.print("Nome della carta: ");
                    String cardName = scanner.nextLine();
                    serverHandler.pickCard(nickname, cardName, "CHARACTER", true);
                    showMenu();
                    break;
                case 2:
                    System.out.print("Nome della carta: ");
                    cardName = scanner.nextLine();
                    serverHandler.pickCard(nickname, cardName, "CHARACTER", false);
                    showMenu();
                    break;
                case 3:
                    serverHandler.endTurn(nickname);
                    myTurn = false;
                    System.out.println("Turno terminato, in attesa...");
                    break;
                default:
                    System.out.println("Scelta non valida");
                    showMenu();
            }
        }

    }
