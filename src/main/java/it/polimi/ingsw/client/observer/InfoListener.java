package it.polimi.ingsw.client.observer;

/**
 * Channel for transient messages outside model state: info lines and
 * errors. Kept separate from {@link ModelListener} so the model stays
 * a durable queryable state, not an event log.
 */
public interface InfoListener {

    /**
     * Reports a status/hint line to the user (e.g. "Connected.", a
     * "next round" countdown). Not an error.
     *
     * @param message the text to display
     */
    void onInfo(String message);

    /**
     * Reports an error line to the user (e.g. a rejected command or
     * a server-side validation failure).
     *
     * @param message the text to display
     */
    void onError(String message);
}
