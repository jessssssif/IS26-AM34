package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientModel;

/**
 * UI-agnostic client view contract (CLI/GUI can implement it).
 */
public interface ClientView {

    void renderLobby(ClientLobbyModel lobbyModel);

    void renderGame(ClientModel gameModel);

    void showError(String message);

    void showInfo(String message);
}
