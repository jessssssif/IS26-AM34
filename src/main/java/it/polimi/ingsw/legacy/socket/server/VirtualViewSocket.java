package it.polimi.ingsw.legacy.socket.server;


/**
 * INTERFACCIA PER L'INVIO DI EVENTI DAL SERVER --> CLIENT
 *
 * Definisce i metodi che il server può chiamare per inviare eventi al client
 * è Interfaccia che il client deve implementare per ricevere eventi
 *
 *
 * showUpdate () --> viene chiamato quanso lo stato del gioco cambia
 * reportError () --> viene chiamato quando c'è un errore
 *
 */

public interface VirtualViewSocket {

    /**
     * Invia un aggiornamento dallo stato client al
     * @param jsonEvent l'evento in formato JSON ( es. { "event" : "FOOD_CHANGE" , "food" : 5}
     */
    void showUpdate (String jsonEvent);


    /**
     * Invia un errore al client
     * @param details descrizione dell'errore
     */
    void reportError (String details);


}
