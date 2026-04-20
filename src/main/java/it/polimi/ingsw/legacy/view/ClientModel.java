package it.polimi.ingsw.legacy.view;

import java.util.ArrayList;
import java.util.List;

/**
 * MODELLO LOCALE DEL CLIENT
 *
 * RESPONSABILITÀ:
 * - Mantiene una copia dello stato del gioco
 * - Notifica gli observer (ClientView) quando lo stato cambia
 * - Riceve eventi dal server tramite showUpdate()
 *
 * PATTERN OBSERVER:
 * - registerObserver() registra la View
 * - updateValue() notifica tutti gli observer
 */

public class ClientModel {

    // Stato del gioco (copia locale)
    private int food;
    private int prestige;
    private boolean myTurn;
    private String lastEvent;

    private final List<ModelObserver> observers = new ArrayList<>();

    /**
     * Registra un observer (la View) per ricevere notifiche
     */
    public void registerObserver(ModelObserver observer) {
        observers.add(observer);
    }

    /**
     * Aggiorna il valore e notifica gli observer
     * Chiamato da SocketClient quando arriva un evento dal server
     */
    public void updateValue(String jsonEvent) {
        this.lastEvent = jsonEvent;

        // Parsing semplificato - in produzione usare Jackson
        if (jsonEvent.contains("\"event\":\"FOOD_CHANGED\"")) {
            // Estrae il nuovo valore del cibo
            int start = jsonEvent.indexOf("\"food\":") + 7;
            int end = jsonEvent.indexOf(",", start);
            if (end == -1) end = jsonEvent.indexOf("}", start);
            this.food = Integer.parseInt(jsonEvent.substring(start, end));
        }

        // Notifica tutti gli observer
        for (ModelObserver observer : observers) {
            observer.onValueUpdate(jsonEvent);
        }
    }

    /**
     * Notifica un errore a tutti gli observer
     */
    public void notifyError(String msg) {
        for (ModelObserver observer : observers) {
            observer.onError(msg);
        }
    }

    // Getter
    public int getFood() { return food; }
    public int getPrestige() { return prestige; }
    public boolean isMyTurn() { return myTurn; }

}
