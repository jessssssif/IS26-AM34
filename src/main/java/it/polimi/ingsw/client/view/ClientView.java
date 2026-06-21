package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;

/**
 * UI-agnostic client view contract. Two channels: {@link InfoListener}
 * (transient strings) and {@code renderLobby/renderGame} (called by
 * Observer when the model changes; EventAppliers do not call views).
 *
 * <p>Implemented by {@link CliClientView} (text-based) and
 * {@link GuiClientView} (JavaFX scene switching).
 */
public interface ClientView extends InfoListener {

    /**
     * Called whenever {@code lobbyModel} changes (e.g. room list refreshed,
     * room joined/left, zombie-room reported). Implementations re-render the
     * lobby/room UI from the model's current state.
     *
     * @param lobbyModel the lobby model observed for changes
     */
    void renderLobby(ClientLobbyModel lobbyModel);

    /**
     * Called whenever {@code gameModel} changes (e.g. turn/board/event
     * updates). Implementations re-render the in-game UI — and, for
     * scene-based views, may transition between scenes based on
     * {@link ClientMatchModel#getInteractionState()}.
     *
     * @param gameModel the match model observed for changes
     */
    void renderGame(ClientMatchModel gameModel);
}
