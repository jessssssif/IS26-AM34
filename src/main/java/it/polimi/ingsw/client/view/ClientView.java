package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;

/**
 * UI-agnostic client view contract. Two channels: {@link InfoListener}
 * (transient strings) and {@code renderLobby/renderGame} (called by
 * Observer when the model changes; EventAppliers do not call views).
 */
public interface ClientView extends InfoListener {

    void renderLobby(ClientLobbyModel lobbyModel);

    void renderGame(ClientMatchModel gameModel);
}
