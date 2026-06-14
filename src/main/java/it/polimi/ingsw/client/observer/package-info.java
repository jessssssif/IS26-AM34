/**
 * Small observer-pattern interfaces used to decouple the client models from
 * the UI layer.
 *
 * <p>{@link it.polimi.ingsw.client.observer.ModelListener} is the
 * model-change observer: {@code onChanged()} is called synchronously by
 * {@link it.polimi.ingsw.client.lobby.ClientLobbyModel} or
 * {@link it.polimi.ingsw.client.match.ClientMatchModel} after every
 * mutation, and the listener pulls whatever state it needs from the model
 * it registered against. Implementations must be cheap — heavy work (e.g.
 * JavaFX scene updates) must be deferred via {@code Platform.runLater}.
 *
 * <p>{@link it.polimi.ingsw.client.observer.InfoListener} is the channel for
 * transient messages that are not part of durable model state: informational
 * lines ({@code onInfo}) and errors ({@code onError}). It is kept separate
 * from {@code ModelListener} so the model remains a durable, queryable state
 * container rather than an event log; {@link it.polimi.ingsw.client.view.ClientView}
 * extends it directly.
 *
 * <h2>Why two interfaces instead of one</h2>
 * {@code ModelListener} and {@code InfoListener} answer different questions:
 * "did the durable state I should re-render from change?" versus "is there a
 * one-off message to show the user?". A reconnect or a full re-render only
 * needs the former; a transient server error needs the latter and would be
 * lost if it were folded into {@code onChanged()}, which carries no payload —
 * by the time a listener reacts, only the model's current state is available,
 * not the history of what changed. Keeping them separate also means a non-UI
 * listener (e.g. a test harness) can register for model changes only, without
 * having to handle or discard info/error callbacks it doesn't care about.
 *
 * @see it.polimi.ingsw.client.lobby
 * @see it.polimi.ingsw.client.match
 * @see it.polimi.ingsw.client.view.ClientView
 */
package it.polimi.ingsw.client.observer;
