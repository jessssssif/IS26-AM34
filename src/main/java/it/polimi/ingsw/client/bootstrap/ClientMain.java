package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyEventApplier;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.lobby.DefaultClientLobbyController;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.DefaultClientMatchController;
import it.polimi.ingsw.client.middleware.rmi.RmiServerProxy;
import it.polimi.ingsw.client.middleware.tcp.TcpServerProxy;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.client.transport.ClientEventRouter;
import it.polimi.ingsw.client.view.CliClientView;
import it.polimi.ingsw.client.view.cli.CliCommandRouter;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.middleware.ServerProxy;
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
 *
 * <pre>
 * java -jar mesos.jar [--cli|--gui] [--tcp|--rmi] [--host H] [--port P] [--nickname N]
 * </pre>
 *
 * <p>UI mode:
 * <ul>
 *   <li>{@code --gui} → JavaFX (mock) client</li>
 *   <li>{@code --cli} → CLI client</li>
 *   <li>no flag and no other args → interactive prompt</li>
 *   <li>no flag but other args present → CLI (args imply intent)</li>
 * </ul>
 *
 * <p>For CLI: default TCP, localhost, port from {@code config.properties},
 * prompt for nickname.
 *
 * <p>Responsibilities, and only these:
 * <ul>
 *   <li>parse CLI args + interactively prompt for missing ones</li>
 *   <li>create the model / event-applier / controller / router graph
 *       and wire the Observer pattern</li>
 *   <li>run a thin read-line loop that hands each line to the
 *       {@link CliCommandRouter}</li>
 *   <li>handle the asynchronous nickname-rejection retry</li>
 * </ul>
 *
 * <p>Command parsing, validation and inspect commands live in
 * {@link CliCommandRouter}. Rendering is triggered automatically by
 * the Observer pattern: the {@link CliClientView} subscribes to both
 * models in {@link #connectAndRunSession} and re-renders whenever the
 * model changes.
 */
public final class ClientMain {

    /** Time to wait for an asynchronous LOBBY_ERROR after create/join. */
    private static final long JOIN_ACK_WAIT_MS =
            ConfigLoader.getLong("client.join.ack.ms", 500);

    private ClientMain() {}

    public static void main(String[] args) {
        // ── UI mode dispatch ───────────────────────────────────────────────
        // --gui  → JavaFX (mock) client
        // --cli  → CLI client
        // neither, no other args → interactive prompt
        // neither, but CLI-specific args present → CLI (the args imply intent)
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
                case "--cli", "--gui" -> {} // already handled above
            }
        }

        if (args.length == 0) {
            String t = cli.readLine("Protocol (tcp/rmi) : ");
            if ("rmi".equalsIgnoreCase(t)) {
                transport = TransportType.RMI;
                port = ConfigLoader.getInt("rmi.port", 1099);
            }
            String h = cli.readLine("Host [localhost]: ");
            if (!h.isBlank()) host = h;
            String p = cli.readLine("Port [" + port + "]: ");
            if (!p.isBlank()) port = Integer.parseInt(p);
        }

        // Nickname is mandatory.
        while (nickname == null || nickname.isBlank()) {
            nickname = cli.readLine("Nickname: ");
        }
        // Normalise once at entry — the server stores nicknames in canonical
        // (lowercase, trimmed) form and tags every recipient-addressed event
        // with that form. The local model must agree, otherwise the
        // {@code isForMe} filters in the lobby/match appliers drop every
        // event whose recipient comes back normalised. Do the same on the
        // retry path in {@link #handlePossibleNicknameRejection}.
        nickname = IdentityNormalizer.normalizeNickname(nickname);

        if (transport == TransportType.RMI) {
            String callbackAddr = detectCallbackAddress(host);
            System.setProperty("java.rmi.server.hostname", callbackAddr);
            System.out.println("[Client] RMI callback address: " + callbackAddr);
        }

        // Re-entrant connect/run loop. If a session ends with the
        // server having rejected the nickname, the user picks a new
        // one and we reconnect.
        while (nickname != null) {
            nickname = connectAndRunSession(cli, host, port, transport, nickname);
        }
    }

    /**
     * Single session lifecycle: connect, wire Observer, run loop,
     * disconnect.
     *
     * @return the new nickname to retry with, or {@code null} if the
     *         session ended normally (quit/exit).
     */
    private static String connectAndRunSession(
            CliClientView cli, String host, int port,
            TransportType transport, String nickname
    ) {
        ServerProxy serverProxy = createServerProxy(transport);

        ClientLobbyModel lobbyModel = createLobbyModel(nickname);
        ClientMatchModel gameModel = createGameModel(nickname);

        // ── Observer wiring ───────────────────────────────────────
        // The CLI view is the View in MVC: it subscribes to both
        // models. Whenever a model mutates, the view re-renders by
        // pulling state. The bootstrap is the only point that knows
        // about both the view and the models — neither knows the
        // other. A future JavaFX view would subscribe the same way.
        lobbyModel.addListener(() -> cli.renderLobby(lobbyModel));
        gameModel.addListener(() -> cli.renderGame(gameModel));

        // EventAppliers receive the InfoListener (the CLI view, in
        // its second role) and the model they have to mutate. They
        // do NOT see the view directly — that is the whole point of
        // the Observer split.
        ClientMatchEventApplier gameAdapter = createGameAdapter(gameModel, cli);
        ClientLobbyEventApplier lobbyAdapter = createLobbyAdapter(lobbyModel, gameModel, cli);
        ClientEventRouter dispatcher = createDispatcher(gameAdapter, lobbyAdapter);

        // Wire: events from network → dispatcher → adapters → model
        // mutation → Observer fires → view re-renders.
        serverProxy.setEventSink(dispatcher::dispatchEvent);
        serverProxy.connect(host, port, nickname);

        cli.onInfo("Connected as " + nickname + " via " + transport);

        // FA4: Check for reconnection after a brief wait for CONNECTION_READY
        try {
            Thread.sleep(300);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }

        ClientLobbyController lobbyController = createLobbyController(serverProxy, lobbyModel);

        RoomId zombie = lobbyModel.getZombieRoomId();
        if (zombie != null) {
            String choice = cli.readLine("The server remembers you were in room " + zombie.value()
                    + ". Reconnect? (y/n): ");
            if ("y".equalsIgnoreCase(choice)) {
                lobbyController.reconnect(zombie);
            }
        }

        lobbyController.refreshOpenRooms();
        // Give the server a brief moment to push ROOM_LIST before the
        // first prompt — otherwise the prompt races ahead of the
        // network round-trip and the user faces a bare "> ".
        try {
            Thread.sleep(200);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }

        try {
            return runCommandLoop(cli, serverProxy, lobbyModel, gameModel, lobbyController);
        } finally {
            serverProxy.disconnect();
        }
    }

    /**
     * Thin loop: read line, hand it to the {@link CliCommandRouter},
     * act on the {@code Result}. The router owns parsing, validation
     * and inspect commands. Result dispatch goes through
     * {@link CliCommandRouter.Result#accept(CliCommandRouter.Result.Handler)}
     * (Visitor pattern) — no runtime type checks here.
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

        // The handler captures the loop's local state via mutable
        // boxes — the inner record-instance methods can't reach
        // {@code return} of the outer method directly, so we collect
        // the decision and act on it after each round-trip.
        class LoopState {
            boolean shutdown = false;
            boolean joinPending = false;
        }
        LoopState state = new LoopState();

        CliCommandRouter.Result.Handler handler = new CliCommandRouter.Result.Handler() {
            @Override public void onContinue()       { /* keep looping */ }
            @Override public void onShutdown()       { state.shutdown = true; }
            @Override public void onJoinAttempt()    { state.joinPending = true; }
        };

        ClientMatchController gameController = null;

        while (true) {
            String line = cli.readLine("> ");

            // In-game controller lifecycle: spawn once when the room
            // transitions to IN_GAME, drop when the room is gone.
            if (lobbyModel.getCurrentRoom() == null) {
                gameController = null;
            } else if (lobbyModel.isCurrentRoomInGame() && gameController == null) {
                gameController = createGameController(serverProxy, gameModel, lobbyModel.getCurrentRoom());
            }

            CliCommandRouter.Result result = router.handle(line, gameController);
            // Reset per-iteration flags before the visitor runs.
            state.joinPending = false;
            result.accept(handler);

            if (state.shutdown) {
                return null;
            }
            if (state.joinPending) {
                String newNick = handlePossibleNicknameRejection(cli, lobbyModel);
                if (newNick != null) return newNick;
            }
        }
    }

    /**
     * After a create/join, the server may have replied with a
     * {@code LOBBY_ERROR} carrying "Player already in room: ...".
     * The event is asynchronous; we wait briefly for it to land,
     * and if it did, ask the user for a new nickname.
     *
     * @return the new nickname to retry with, or {@code null} if no
     *         rejection arrived.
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
            case TCP -> new TcpServerProxy();
            case RMI -> new RmiServerProxy();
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