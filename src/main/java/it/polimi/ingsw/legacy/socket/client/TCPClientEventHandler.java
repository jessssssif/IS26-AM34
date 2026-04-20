package it.polimi.ingsw.legacy.socket.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.legacy.socket.server.SocketClientHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
     * GESTORE DEGLI EVENTI PER UN SINGOLO CLIENT
     *
     * RESPONSABILITÀ:
     * 1. Riceve eventi da JSONManager (es. errori, conferme)
     * 2. Li serializza in formato JSON
     * 3. Li invia SOLO al client associato (unicast)
     *
     * DIFFERENZA DA TCPServerEventHandler:
     * - Non ha la lista di tutti i client
     * - Invia sempre e solo al client associato nel costruttore
     *
     * QUANDO VIENE USATO:
     * - Per inviare errori a un client specifico
     * - Per risposte immediate a comandi (es. "comando ricevuto")
     * - Non per gli eventi di gioco (quelli vanno in broadcast/unicast con TCPServerEventHandler)
     */


    public class TCPClientEventHandler implements EventHandler {


        /**
         * Il client specifico a cui inviare gli eventi
         */
        private final SocketClientHandler client;


        /**
         * Mappa temporanea che accumula i campi dell'evento corrente
         */
        private final Map<String, Object> current = new LinkedHashMap<>();


        /**
         * ObjectMapper di Jackson - converte oggetti Java in JSON
         */
        private final ObjectMapper mapper = new ObjectMapper();



        /**
         * Costruttore
         * @param client il client specifico a cui inviare gli eventi
         */
        public TCPClientEventHandler(SocketClientHandler client) {
            this.client = client;
        }



        // 3. IMPLEMENTAZIONE DEI METODI DI EventHandler



        /**
         * Aggiunge un campo all'evento corrente
         *
         * @param key   nome del campo
         * @param value valore del campo
         */
        @Override
        public void AddEvent(String key, Object value) {
            current.put(key, value);
        }


        /**
         * Serializza l'evento in JSON e lo invia al client associato
         *
         * DIFFERENZA DA TCPServerEventHandler:
         * - Non controlla il campo "recipient"
         * - Invia sempre al client associato
         */
        @Override
        public void SendAllEvents() {
            if (current.isEmpty()) return;


            try {
                // Serializza in JSON
                String json = mapper.writeValueAsString(current);
                // Esempio: {"event":"ERROR","message":"Cibo insufficiente"}


                // Invia SOLO al client associato
                client.showUpdate(json);


            } catch (Exception e) {
                System.err.println("[TCP ClientEventHandler] Errore: " + e.getMessage());
            } finally {
                // Svuota la mappa per il prossimo evento
                current.clear();
            }
        }


    }

