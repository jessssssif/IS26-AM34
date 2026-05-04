package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;

/**
 * UI-agnostic client view contract (CLI/GUI can implement it).
 */
public interface ClientView {

    void renderLobby(ClientLobbyModel lobbyModel);

    void renderGame(ClientMatchModel gameModel);

    void showError(String message);

    void showInfo(String message);
}
