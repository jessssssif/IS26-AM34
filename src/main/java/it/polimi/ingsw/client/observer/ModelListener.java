package it.polimi.ingsw.client.observer;

/**
 * Observer for client-side model changes. {@link #onChanged()} is
 * called synchronously from the model after every mutation; the
 * listener pulls whatever state it needs from the model it registered
 * against. Implementations must be cheap (defer heavy work, e.g.
 * Platform.runLater for JavaFX).
 */
@FunctionalInterface
public interface ModelListener {

    /**
     * Notifies that the registered model's state has changed. Called
     * synchronously from the model thread; see the class-level docs for
     * the threading contract.
     */
    void onChanged();
}
