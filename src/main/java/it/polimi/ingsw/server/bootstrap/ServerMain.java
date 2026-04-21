package it.polimi.ingsw.server.bootstrap;

import it.polimi.ingsw.server.handler.rmi.RmiServerNetworkHandler;
import it.polimi.ingsw.server.handler.tcp.TcpServerNetworkHandler;
import it.polimi.ingsw.server.lobby.LobbyServiceImpl;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.shared.handler.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.lobby.*;
import it.polimi.ingsw.shared.match.*;

/**
 * Server bootstrap.
 *
 * <pre>
 * java -jar mesos.jar [--tcp-port N] [--rmi-port N] [--tcp-only] [--rmi-only]
 * </pre>
 *
 * Default: starts both TCP (port 12345) and RMI (port 1099).
 */
public final class ServerMain {

    private static final int DEFAULT_TCP_PORT = 12345;
    private static final int DEFAULT_RMI_PORT = 1099;

    private ServerMain() {}

    public static void main(String[] args) throws Exception {
        int     tcpPort = DEFAULT_TCP_PORT;
        int     rmiPort = DEFAULT_RMI_PORT;
        boolean noTcp   = false;
        boolean noRmi   = false;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--tcp-port" -> tcpPort = Integer.parseInt(args[++i]);
                case "--rmi-port" -> rmiPort = Integer.parseInt(args[++i]);
                case "--tcp-only" -> noRmi = true;
                case "--rmi-only" -> noTcp = true;
            }
        }

        ServerRoomDirectory      roomDir  = createRoomDirectory();
        ServerConnectionRegistry registry = createConnectionRegistry();

        LobbyView    lobbyView    = new ServerLobbyViewAdapter(registry);
        LobbyService lobbyService = createLobbyService(roomDir, lobbyView, registry);
        ServerControllerApi ctrl  = createControllerApi(roomDir);

        if (!noTcp) { createTcpHandler(registry, lobbyService, ctrl).start(tcpPort); System.out.println("[Server] TCP port " + tcpPort); }
        if (!noRmi) { createRmiHandler(registry, lobbyService, ctrl).start(rmiPort); System.out.println("[Server] RMI port " + rmiPort); }

        System.out.println("[Server] Ready. Press Ctrl+C to exit.");
        Thread.currentThread().join();
    }

    // ── Factory methods ────────────────────────────────────────────────────

    public static ServerRoomDirectory createRoomDirectory() {
        return new ServerRoomDirectory();
    }

    public static ServerConnectionRegistry createConnectionRegistry() {
        return new ServerConnectionRegistry();
    }

    /**
     * Creates the lobby service.
     *
     * @param connectionRegistry required so that {@link LobbyServiceImpl#startRoom}
     *                           can wire the new GameStateController to the network.
     */
    public static LobbyService createLobbyService(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry
    ) {
        return new LobbyServiceImpl(roomDirectory, lobbyView, connectionRegistry);
    }

    public static ServerControllerApi createControllerApi(ServerRoomDirectory roomDirectory) {
        return new RoomRoutingControllerApi(roomDirectory);
    }

    public static ServerNetworkHandler createTcpHandler(ServerConnectionRegistry registry,
                                                        LobbyService lobbyService,
                                                        ServerControllerApi controllerApi) {
        return new TcpServerNetworkHandler(
                registry, lobbyService, controllerApi, new TcpMessageCodec());
    }

    public static ServerNetworkHandler createRmiHandler(ServerConnectionRegistry registry,
                                                        LobbyService lobbyService,
                                                        ServerControllerApi controllerApi) {
        try {
            return new RmiServerNetworkHandler(registry, lobbyService, controllerApi);
        } catch (java.rmi.RemoteException ex) {
            throw new IllegalStateException("Cannot create RMI handler", ex);
        }
    }
}
