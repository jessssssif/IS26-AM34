package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.handler.ClientEventDispatcher;
import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.client.handler.rmi.RmiClientNetworkHandler;
import it.polimi.ingsw.client.handler.tcp.TcpClientNetworkHandler;
import it.polimi.ingsw.client.lobby.*;
import it.polimi.ingsw.client.match.*;
import it.polimi.ingsw.client.view.*;
import it.polimi.ingsw.shared.handler.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.protocol.*;

/**
 * Client bootstrap.
 *
 * <pre>
 * java -jar mesos.jar [--tcp|--rmi] [--host H] [--port P] [--nickname N]
 * </pre>
 *
 * Default: TCP, localhost, port 12345, random nickname.
 */
public final class ClientMain {

    private ClientMain() {}

    public static void main(String[] args) throws Exception {
        String        host      = "localhost";
        int           port      = 12345;
        String        nickname  = "Player_" + (int)(Math.random() * 1000);
        TransportType transport = TransportType.TCP;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--rmi"      -> { transport = TransportType.RMI; port = 1099; }
                case "--tcp"      -> transport = TransportType.TCP;
                case "--host"     -> host     = args[++i];
                case "--port"     -> port     = Integer.parseInt(args[++i]);
                case "--nickname" -> nickname = args[++i];
            }
        }

        if (args.length == 0) {
            var cli = (CliClientView) createView();
            String t = cli.readLine("Protocol (tcp/rmi) [tcp]: ");
            if ("rmi".equalsIgnoreCase(t)) { transport = TransportType.RMI; port = 1099; }
            String h = cli.readLine("Host [localhost]: "); if (!h.isBlank()) host = h;
            String p = cli.readLine("Port [" + port + "]: "); if (!p.isBlank()) port = Integer.parseInt(p);
            nickname = cli.readLine("Nickname: ");
        }

        ClientView view = createView();
        ClientNetworkHandler networkHandler = createNetworkHandler(transport);

        ClientLobbyModel lobbyModel = createLobbyModel(nickname);
        ClientModel      gameModel  = createGameModel(nickname);

        ClientVirtualViewAdapter gameAdapter  = createGameAdapter(gameModel, view);
        ClientLobbyViewAdapter   lobbyAdapter = createLobbyAdapter(lobbyModel, view);
        ClientEventDispatcher    dispatcher   = createDispatcher(gameAdapter, lobbyAdapter);

        // Wire: events from network → dispatcher → adapters → model/view.
        networkHandler.setEventSink(dispatcher::dispatchEvent);
        networkHandler.connect(host, port, nickname);

        view.showInfo("Connected as " + nickname + " via " + transport);

        ClientLobbyController lobbyController = createLobbyController(networkHandler, lobbyModel);
        lobbyController.refreshOpenRooms();
        view.renderLobby(lobbyModel);
    }

    // ── Factory methods ────────────────────────────────────────────────────

    public static ClientView createView() { return new CliClientView(); }

    public static ClientNetworkHandler createNetworkHandler(TransportType transportType) {
        return switch (transportType) {
            case TCP -> new TcpClientNetworkHandler(new TcpMessageCodec());
            case RMI -> {
                try { yield new RmiClientNetworkHandler(); }
                catch (java.rmi.RemoteException ex) {
                    throw new IllegalStateException("Cannot create RMI client", ex);
                }
            }
        };
    }

    public static ClientModel      createGameModel(String nickname)  { return new ClientModel(nickname); }
    public static ClientLobbyModel createLobbyModel(String nickname) { return new ClientLobbyModel(nickname); }

    public static ClientVirtualViewAdapter createGameAdapter(ClientModel m, ClientView v) {
        return new ClientVirtualViewAdapter(m, v);
    }
    public static ClientLobbyViewAdapter createLobbyAdapter(ClientLobbyModel m, ClientView v) {
        return new ClientLobbyViewAdapter(m, v);
    }
    public static ClientEventDispatcher createDispatcher(ClientVirtualViewAdapter g, ClientLobbyViewAdapter l) {
        return new ClientEventDispatcher(g, l);
    }
    public static ClientLobbyController createLobbyController(
            ClientNetworkHandler h, ClientLobbyModel m) {
        return new DefaultClientLobbyController(h, m);
    }
}
