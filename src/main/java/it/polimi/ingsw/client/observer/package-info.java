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
 * @see it.polimi.ingsw.client.lobby
 * @see it.polimi.ingsw.client.match
 * @see it.polimi.ingsw.client.view.ClientView
 */
package it.polimi.ingsw.client.observer;
