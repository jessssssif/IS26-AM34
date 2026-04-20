package it.polimi.ingsw.legacy.view;

/**
 * INTERFACCIA PER GLI OBSERVER DEL CLIENT MODEL
 *
 * RESPONSABILITÀ:
 * - La View implementa questa interfaccia per ricevere aggiornamenti
 * - ClientModel chiama questi metodi quando lo stato cambia
 */

public interface ModelObserver {
    /**
     * Chiamato quando lo stato del gioco cambia
     * @param jsonEvent l'evento in formato JSON
     */
    void onValueUpdate(String jsonEvent);

    /**
     * Chiamato quando c'è un errore
     * @param message descrizione dell'errore
     */
    void onError(String message);

}
