package it.polimi.ingsw.client.observer;

/**
 * Channel for transient messages that do not belong to model state:
 * informational lines ("It's mario's turn", "Card picked: HUNTER")
 * and error messages ("Invalid position").
 *
 * <p>Kept separate from {@link ModelListener} on purpose. The model
 * is the durable, queryable state; info/error messages are events
 * that are shown once and then forgotten. Mixing them would force
 * either an event log inside the model (bloating it) or a render-
 * with-side-effects pattern in the listener.
 *
 * <p>Both methods are non-default to force every implementation to
 * decide explicitly how to surface info versus errors (e.g. CLI
 * prefixes vs. JavaFX dialog vs. JavaFX status bar).
 */
public interface InfoListener {

    /** A non-error informational line for the user. */
    void onInfo(String message);

    /** An error line for the user. */
    void onError(String message);
}
