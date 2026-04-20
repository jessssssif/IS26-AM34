package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.handler.ClientEventDispatcher;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.lobby.ClientLobbyViewAdapter;
import it.polimi.ingsw.client.match.ClientModel;
import it.polimi.ingsw.client.view.CliClientView;
import it.polimi.ingsw.client.view.ClientView;
import it.polimi.ingsw.client.match.ClientVirtualViewAdapter;
import it.polimi.ingsw.client.match.DefaultClientController;
import it.polimi.ingsw.client.lobby.DefaultClientLobbyController;
import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

/**
 * Client bootstrap skeleton for lobby + in-game flows.
 */
public final class ClientMain {

    private ClientMain() {
    }

    public static void main(String[] args) {
        ClientView view = createView();
        view.showInfo("CLI client skeleton started.");
        view.showInfo("Network bootstrap is still pending in ClientMain.");
    }

    public static ClientView createView() {
        return new CliClientView();
    }

    public static ClientNetworkHandler createNetworkHandler(TransportType transportType) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ClientModel createGameModel(String nickname) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ClientLobbyModel createLobbyModel(String nickname) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ClientVirtualViewAdapter createGameAdapter(ClientModel gameModel, ClientView view) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ClientLobbyViewAdapter createLobbyAdapter(ClientLobbyModel lobbyModel, ClientView view) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ClientEventDispatcher createDispatcher(
            ClientVirtualViewAdapter gameAdapter,
            ClientLobbyViewAdapter lobbyAdapter
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static DefaultClientController createGameController(
            ClientNetworkHandler networkHandler,
            ClientModel gameModel,
            ClientView view,
            RoomId roomId
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ClientLobbyController createLobbyController(
            ClientNetworkHandler networkHandler,
            ClientLobbyModel lobbyModel,
            ClientView view
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
