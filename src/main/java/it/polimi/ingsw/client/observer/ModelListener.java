package it.polimi.ingsw.client.observer;

/**
 * Observer for client-side model changes.
 *
 * <p>The contract is intentionally minimal — {@link #onChanged()}
 * carries no arguments. The listener is expected to know which
 * model it observes (it registered against a specific instance)
 * and to pull whatever state it needs from that model on its own.
 *
 * <p>This keeps the model agnostic of <em>what</em> changed and
 * lets each view decide how granular its re-render is. The CLI
 * just re-prints everything; a JavaFX view can read what it needs
 * and let JavaFX bindings dirty-check.
 *
 * <p>Implementations should be cheap: this is called synchronously
 * from the model after every mutation. Heavy work (e.g. JavaFX UI
 * updates from a non-FX thread) must be deferred by the listener.
 */
@FunctionalInterface
public interface ModelListener {
    void onChanged();
}
