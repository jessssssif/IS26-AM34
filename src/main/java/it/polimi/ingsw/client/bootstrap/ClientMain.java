package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyEventApplier;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.lobby.DefaultClientLobbyController;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.DefaultClientMatchController;
import it.polimi.ingsw.client.middleware.ServerProxyImpl;
import it.polimi.ingsw.client.transport.rmi.RmiClientTransport;
import it.polimi.ingsw.client.transport.tcp.TcpClientTransport;
import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;

import java.rmi.RemoteException;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.client.transport.ClientEventRouter;
import it.polimi.ingsw.client.view.CliClientView;
import it.polimi.ingsw.client.view.cli.CliCommandRouter;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.protocol.ServerProxy;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.Enumeration;
import java.util.Locale;

/**
 * Client bootstrap.
 * <pre>
 * java -jar mesos.jar [--cli|--gui] [--tcp|--rmi] [--host H] [--port P] [--nickname N]
 * </pre>
 *
 * <p>UI: {@code --gui} → JavaFX, {@code --cli} → CLI, no flag → prompt
 * (or CLI if args imply intent). CLI defaults: TCP, localhost, port from
 * {@code config.properties}, nickname prompted.
 *
 * <p>This class only bootstraps: parses args, builds the model /
 * event-applier / controller / router graph, wires the Observer pattern,
 * and runs the read-line loop. Command parsing is in
 * {@link CliCommandRouter}.
 */
public final class ClientMain {

    /** Time to wait for an asynchronous LOBBY_ERROR after create/join. */
    private static final long JOIN_ACK_WAIT_MS =
            ConfigLoader.getLong("client.join.ack.ms", 500);
    private static final long CONNECTION_READY_WAIT_MS =
            ConfigLoader.getLong("client.connection.ready.wait.ms", 300);

    private ClientMain() {}

    public static void main(String[] args) {
        // Fail-fast on RMI calls > 10s, otherwise an unreachable host hangs
        // for minutes on the default OS TCP timeout. Set before any RMI class loads.
        System.setProperty("sun.rmi.transport.tcp.responseTimeout", "10000");

        // UI mode dispatch: --gui / --cli / interactive prompt if no args.
        boolean wantsGui = false;
        boolean wantsCli = false;
        for (String a : args) {
            if ("--gui".equals(a)) wantsGui = true;
            else if ("--cli".equals(a)) wantsCli = true;
        }
        if (!wantsGui && !wantsCli && args.length == 0) {
            String choice = new CliClientView()
                    .readLine("Interface (cli/gui) [cli]: ")
                    .trim().toLowerCase(Locale.ROOT);
            if (choice.equals("gui") || choice.equals("g")) wantsGui = true;
        }
        if (wantsGui) {
            JavaFXApp.main(args);
            return;
        }

        String host = "localhost";
        int port = ConfigLoader.getInt("tcp.port", 12345);
        String nickname = null;
        TransportType transport = TransportType.TCP;
        CliClientView cli = new CliClientView();

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--rmi" -> { transport = TransportType.RMI; port = ConfigLoader.getInt("rmi.port", 1099); }
                case "--tcp" -> transport = TransportType.TCP;
                case "--host" -> host = args[++i];
                case "--port" -> port = Integer.parseInt(args[++i]);
                case "--nickname" -> nickname = args[++i];
                case "--cli", "--gui" -> {} // handled above
            }
        }

        if (args.length == 0) {
            String t = cli.readLine("Protocol (tcp/rmi) [tcp]: ");
            if ("rmi".equalsIgnoreCase(t)) {
                transport = TransportType.RMI;
                port = ConfigLoader.getInt("rmi.port", 1099);
            }
            String h = cli.readLine("Host [localhost]: ");
            if (!h.isBlank()) host = h;
            String p = cli.readLine("Port [" + port + "]: ");
            if (!p.isBlank()) port = Integer.parseInt(p);
        }

        while (nickname == null || nickname.isBlank()) {
            nickname = cli.readLine("Nickname: ");
        }
        // Normalise at entry so the local model agrees with the server's canonical
        // form; otherwise isForMe drops every recipient-addressed event.
        nickname = IdentityNormalizer.normalizeNickname(nickname);

        if (transport == TransportType.RMI) {
            String callbackAddr = detectCallbackAddress(host);
            System.setProperty("java.rmi.server.hostname", callbackAddr);
            System.out.println("[Client] RMI callback address: " + callbackAddr);
        }

        // Re-entrant: if the server rejected the nickname, the user picks
        // a new one and we reconnect.
        while (nickname != null) {
            try {
                nickname = connectAndRunSession(cli, host, port, transport, nickname);
            } catch (IllegalStateException ex) {
                cli.onError(ex.getMessage());
                return;
            }
        }
    }

    /**
     * Single session lifecycle: connect, wire Observer, run loop, disconnect.
     * @return new nickname to retry with, or {@code null} on normal exit.
     */
    private static String connectAndRunSession(
            CliClientView cli, String host, int port,
            TransportType transport, String nickname
    ) {
        ServerProxy serverProxy = createServerProxy(transport);

        ClientLobbyModel lobbyModel = createLobbyModel(nickname);
        ClientMatchModel gameModel = createGameModel(nickname);

        // CLI view subscribes to both models; re-renders on every mutation.
        lobbyModel.addListener(() -> {
            if (!lobbyModel.isCurrentRoomInGame()) cli.renderLobby(lobbyModel);
        });
        gameModel.addListener(() -> {
            if (lobbyModel.isCurrentRoomInGame()) cli.renderGame(gameModel);
        });

        ClientMatchEventApplier gameAdapter = createGameAdapter(gameModel, cli);
        ClientLobbyEventApplier lobbyAdapter = createLobbyAdapter(lobbyModel, gameModel, cli);
        ClientEventRouter dispatcher = createDispatcher(gameAdapter, lobbyAdapter);

        // Wire: network → dispatcher → adapters → model → Observer → view.
        serverProxy.setEventSink(dispatcher::dispatchEvent);
        if (!serverProxy.connect(host, port, nickname)) {
            // Nickname refused by the server: the explicit reason was already
            // printed through the standard error channel. Prompt for a different
            // nickname and reconnect (null quits the re-entrant outer loop).
            serverProxy.disconnect();
            String retry = cli.readLine("Choose a different nickname (blank to quit): ");
            return (retry == null || retry.isBlank()) ? null : retry;
        }

        cli.onInfo("Connected as " + nickname + " via " + transport);

        ClientLobbyController lobbyController = createLobbyController(serverProxy, lobbyModel);

        // Send the first request so the server binds our nickname and fires
        // CONNECTION_READY (carrying the zombie room ID if we were mid-game).
        lobbyController.refreshOpenRooms();

        // Wait for CONNECTION_READY and ROOM_LIST to arrive.
        try {
            Thread.sleep(CONNECTION_READY_WAIT_MS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }

        if (lobbyModel.consumePreviousMatchEnded()) {
            cli.onInfo("Your previous match has ended.");
        }

        // FA4: if the server remembers us from a previous session, prompt to reconnect.
        RoomId zombie = lobbyModel.getZombieRoomId();
        if (zombie != null) {
            String choice = cli.readLine("The server remembers you were in room " + zombie.value()
                    + ". Reconnect? (y/n): ");
            if ("y".equalsIgnoreCase(choice)) {
                lobbyController.reconnect(zombie);
            } else {
                // Declining is a voluntary leave: detach from the old room.
                lobbyController.leaveRoom(zombie);
                lobbyModel.setZombieRoomId(null);
            }
        }

        try {
            return runCommandLoop(cli, serverProxy, lobbyModel, gameModel, lobbyController);
        } finally {
            serverProxy.disconnect();
        }
    }

    /**
     * Read-line loop. Parsing lives in {@link CliCommandRouter}; here we
     * only dispatch on its {@link CliCommandRouter.Result}.
     */
    private static String runCommandLoop(
            CliClientView cli,
            ServerProxy serverProxy,
            ClientLobbyModel lobbyModel,
            ClientMatchModel gameModel,
            ClientLobbyController lobbyController
    ) {
        CliCommandRouter router = new CliCommandRouter(
                cli, cli, lobbyModel, gameModel, lobbyController);

        ClientMatchController gameController = null;

        while (true) {
            String line;
            try {
                line = cli.readLine("> ");
            } catch (java.util.NoSuchElementException eof) {
                // stdin closed (terminal closed / Ctrl+D): exit cleanly so the
                // finally in connectAndRunSession disconnects and the server is
                // notified, instead of propagating an uncaught exception.
                return null;
            }

            // Match controller lifecycle: spawn on IN_GAME, drop on room exit.
            if (lobbyModel.getCurrentRoom() == null) {
                gameController = null;
            } else if (lobbyModel.isCurrentRoomInGame() && gameController == null) {
                gameController = createGameController(serverProxy, gameModel, lobbyModel.getCurrentRoom());
            }

            switch (router.handle(line, gameController)) {
                case CONTINUE -> { /* keep looping */ }
                case SHUTDOWN -> { return null; }
                case JOIN_ATTEMPT -> {
                    String newNick = handlePossibleNicknameRejection(cli, lobbyModel);
                    if (newNick != null) return newNick;
                }
            }
        }
    }

    /**
     * After create/join, the server may async-reply with LOBBY_ERROR
     * "Player already in room: …". Wait briefly and, if so, prompt
     * for a new nickname.
     * @return the new nickname, or {@code null} if no rejection arrived.
     */
    private static String handlePossibleNicknameRejection(
            CliClientView cli, ClientLobbyModel lobbyModel
    ) {
        try {
            Thread.sleep(JOIN_ACK_WAIT_MS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return null;
        }
        String error = lobbyModel.consumeLastErrorMessage();
        if (error == null || !error.toLowerCase(Locale.ROOT).contains("already in room")) {
            return null;
        }
        cli.onInfo("Nickname already taken in that room. Please choose another one.");
        String newNickname = null;
        while (newNickname == null || newNickname.isBlank()) {
            newNickname = cli.readLine("New nickname: ");
        }
        return IdentityNormalizer.normalizeNickname(newNickname);
    }

    // ── Factory methods (kept package-public so tests can substitute) ──

    public static ServerProxy createServerProxy(TransportType transportType) {
        return switch (transportType) {
            case TCP -> new ServerProxyImpl(new TcpClientTransport(new TcpMessageCodec()));
            case RMI -> {
                try {
                    yield new ServerProxyImpl(new RmiClientTransport());
                } catch (RemoteException ex) {
                    throw new IllegalStateException("Cannot create RMI client", ex);
                }
            }
        };
    }

    public static ClientMatchModel createGameModel(String nickname) {
        return new ClientMatchModel(nickname);
    }

    public static ClientLobbyModel createLobbyModel(String nickname) {
        return new ClientLobbyModel(nickname);
    }

    public static ClientMatchEventApplier createGameAdapter(ClientMatchModel m, InfoListener info) {
        return new ClientMatchEventApplier(m, info);
    }

    public static ClientLobbyEventApplier createLobbyAdapter(ClientLobbyModel m,
                                                             ClientMatchModel match,
                                                             InfoListener info) {
        return new ClientLobbyEventApplier(m, match, info);
    }

    public static ClientEventRouter createDispatcher(ClientMatchEventApplier g, ClientLobbyEventApplier l) {
        return new ClientEventRouter(g, l);
    }

    public static ClientLobbyController createLobbyController(
            ServerProxy proxy, ClientLobbyModel m
    ) {
        return new DefaultClientLobbyController(proxy, m);
    }

    public static ClientMatchController createGameController(
            ServerProxy proxy, ClientMatchModel m, RoomId roomId
    ) {
        return new DefaultClientMatchController(proxy, m, roomId);
    }

    // ── RMI callback hostname autodetection ───────────────────────

    private static String detectCallbackAddress(String serverHost) {
        try (DatagramSocket s = new DatagramSocket()) {
            s.connect(InetAddress.getByName(serverHost), 1);
            String addr = s.getLocalAddress().getHostAddress();
            if (addr != null && !addr.equals("0.0.0.0")) return addr;
        } catch (Exception ignored) {}
        // Fallback: walk interfaces.
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    boolean isIPv4 = addr.getAddress().length == 4;
                    if (isIPv4
                            && !addr.isLoopbackAddress()
                            && !addr.isLinkLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (SocketException ignored) {}
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (UnknownHostException ignored) {
            return "localhost";
        }
    }
}