package it.polimi.ingsw.server.bootstrap;

import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.match.VirtualView;
import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.handler.tcp.TcpMessageCodec;
import it.polimi.ingsw.server.handler.rmi.RmiServerNetworkHandler;
import it.polimi.ingsw.server.handler.tcp.TcpServerNetworkHandler;
import it.polimi.ingsw.server.lobby.LobbyServiceImpl;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerNetworkHandler;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.server.network.ServerVirtualView;

/**
 * Server bootstrap skeleton for lobby + room-aware network stack.
 */
public final class ServerMain {

    private ServerMain() {
    }

    public static void main(String[] args) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ServerRoomDirectory createRoomDirectory() {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ServerConnectionRegistry createConnectionRegistry() {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static LobbyService createLobbyService(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ServerControllerApi createControllerApi(ServerRoomDirectory roomDirectory) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static VirtualView createRoomVirtualView(
            ServerConnectionRegistry connectionRegistry,
            RoomId roomId
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static ServerNetworkHandler createTcpHandler(
            ServerConnectionRegistry connectionRegistry,
            LobbyService lobbyService,
            ServerControllerApi controllerApi
    ) {
        return new TcpServerNetworkHandler(
                connectionRegistry,
                lobbyService,
                controllerApi,
                new TcpMessageCodec()
        );
    }

    public static ServerNetworkHandler createRmiHandler(
            ServerConnectionRegistry connectionRegistry,
            LobbyService lobbyService,
            ServerControllerApi controllerApi
    ) {
        return new RmiServerNetworkHandler(connectionRegistry, lobbyService, controllerApi);
    }
}
