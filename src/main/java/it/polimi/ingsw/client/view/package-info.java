/**
 * UI-agnostic client view contract and its two concrete front ends.
 *
 * <p>{@link it.polimi.ingsw.client.view.ClientView} defines two notification
 * channels: {@code InfoListener} for transient info/error strings, and
 * {@code renderLobby}/{@code renderGame}, called by the Observer
 * ({@code ModelListener}) when {@link it.polimi.ingsw.client.lobby.ClientLobbyModel}
 * or {@link it.polimi.ingsw.client.match.ClientMatchModel} change.
 * EventAppliers never call the view directly — they only mutate the
 * models, which then notify their listeners.
 *
 * <p>{@link it.polimi.ingsw.client.view.CliClientView} is the text-based
 * implementation: it renders the lobby/room/game state as formatted text
 * (delegating colouring to {@link it.polimi.ingsw.client.view.cli.Printer})
 * and prints info/error lines directly.
 * {@link it.polimi.ingsw.client.view.GuiClientView} is the JavaFX
 * implementation: it switches between scenes
 * ({@link it.polimi.ingsw.client.view.gui.controller}) based on lobby/match
 * state, and routes info/error messages to the in-game notification bar
 * ({@link it.polimi.ingsw.client.view.gui.controller.GameNotificationService})
 * or, outside a match, to a JavaFX {@code Alert}.
 *
 * @see it.polimi.ingsw.client.view.cli
 * @see it.polimi.ingsw.client.view.gui
 */
package it.polimi.ingsw.client.view;
