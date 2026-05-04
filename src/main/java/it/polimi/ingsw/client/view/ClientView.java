package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;

/**
 * UI-agnostic client view contract.
 *
 * <p>Composes two channels:
 * <ul>
 *   <li>{@link InfoListener} — transient strings (info/error)</li>
 *   <li>{@code renderLobby/renderGame} — pulls from observable models;
 *       called by {@code Cli*} adapters in response to model changes,
 *       not by the EventAppliers (the EventAppliers do not know views
 *       any more)</li>
 * </ul>
 *
 * <p>A concrete view also typically registers itself as a
 * {@code ModelListener} on each model — the registration is the
 * subject's job (in our case, the bootstrap), not the interface's.
 */
public interface ClientView extends InfoListener {

    void renderLobby(ClientLobbyModel lobbyModel);

    void renderGame(ClientMatchModel gameModel);
}
