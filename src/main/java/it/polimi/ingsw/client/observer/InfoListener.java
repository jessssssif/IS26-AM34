package it.polimi.ingsw.client.observer;

/**
 * Channel for transient messages outside model state: info lines and
 * errors. Kept separate from {@link ModelListener} so the model stays
 * a durable queryable state, not an event log.
 */
public interface InfoListener {

    /** Informational line. */
    void onInfo(String message);

    /** Error line. */
    void onError(String message);
}
