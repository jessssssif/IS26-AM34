package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.middleware.rmi.RmiServerProxy;
import it.polimi.ingsw.client.middleware.tcp.TcpServerProxy;
import it.polimi.ingsw.client.transport.ClientEventRouter;
import it.polimi.ingsw.client.lobby.*;
import it.polimi.ingsw.client.match.*;
import it.polimi.ingsw.client.view.*;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.middleware.ServerProxy;
import it.polimi.ingsw.shared.protocol.*;

import java.net.*;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Set;

/**
 * Client bootstrap.
 * <p>
 * <pre>
 * java -jar mesos.jar [--tcp|--rmi] [--host H] [--port P] [--nickname N]
 * </pre>
 * <p>
 * Default: TCP, localhost, port 12345, random nickname.
 */
public final class ClientMain {

    private ClientMain() {}

    public static void main(String[] args) {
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
            }
        }

        if (args.length == 0) {
            String t = cli.readLine("Protocol (tcp/rmi) : ");
            if ("rmi".equalsIgnoreCase(t)) { transport = TransportType.RMI; port = ConfigLoader.getInt("rmi.port", 1099); }
            String h = cli.readLine("Host [localhost]: "); if (!h.isBlank()) host = h;
            String p = cli.readLine("Port [" + port + "]: "); if (!p.isBlank()) port = Integer.parseInt(p);
        }

        // Nickname is mandatory: keep asking until the user provides one.
        // Applies both to fully-interactive launches and to flag launches
        // that omit --nickname.
        while (nickname == null || nickname.isBlank()) {
            nickname = cli.readLine("Nickname: ");
        }

        if (transport == TransportType.RMI) {
            String callbackAddr = detectCallbackAddress(host);
            System.setProperty("java.rmi.server.hostname", callbackAddr);
            System.out.println("[Client] RMI callback address: " + callbackAddr);
        }

        // Re-entrant connect/run loop. If the user picks a nickname that
        // collides with someone already in a room they tried to join,
        // {@link #connectAndRunSession} returns the new nickname the user
        // chose and we reconnect with it; otherwise it returns null and
        // we exit normally.
        while (nickname != null) {
            nickname = connectAndRunSession(cli, host, port, transport, nickname);
        }
    }

    /**
     * Single session: connect with the given nickname, refresh the lobby,
     * run the command loop. If during the session the server rejects the
     * nickname (because another player with the same nickname is already
     * in the room being joined), this method asks the user for a new
     * nickname and returns it; the caller will reconnect.
     *
     * @return the new nickname to retry with, or {@code null} if the
     *         session ended normally.
     */
    private static String connectAndRunSession(
            CliClientView cli, String host, int port,
            TransportType transport, String nickname
    ) {
        ServerProxy serverProxy = createServerProxy(transport);

        ClientLobbyModel lobbyModel = createLobbyModel(nickname);
        ClientMatchModel gameModel = createGameModel(nickname);

        ClientMatchEventApplier gameAdapter = createGameAdapter(gameModel, cli);
        ClientLobbyEventApplier lobbyAdapter = createLobbyAdapter(lobbyModel, cli);
        ClientEventRouter dispatcher = createDispatcher(gameAdapter, lobbyAdapter);

        // Wire: events from network → dispatcher → adapters → model/view.
        serverProxy.setEventSink(dispatcher::dispatchEvent);
        serverProxy.connect(host, port, nickname);

        cli.showInfo("Connected as " + nickname + " via " + transport);

        ClientLobbyController lobbyController = createLobbyController(serverProxy, lobbyModel);
        lobbyController.refreshOpenRooms();
        cli.renderLobby(lobbyModel);

        try {
            return runCommandLoop(cli, serverProxy, lobbyModel, gameModel, lobbyController);
        } finally {
            serverProxy.disconnect();
        }
    }

    // ── Factory methods ────────────────────────────────────────────────────

    public static ServerProxy createServerProxy(TransportType transportType) {
        return switch (transportType) {
            case TCP -> new TcpServerProxy();
            case RMI -> new RmiServerProxy();
        };
    }

    public static ClientMatchModel createGameModel(String nickname) { return new ClientMatchModel(nickname); }
    public static ClientLobbyModel createLobbyModel(String nickname) { return new ClientLobbyModel(nickname); }

    public static ClientMatchEventApplier createGameAdapter(ClientMatchModel m, ClientView v) {
        return new ClientMatchEventApplier(m, v);
    }
    public static ClientLobbyEventApplier createLobbyAdapter(ClientLobbyModel m, ClientView v) {
        return new ClientLobbyEventApplier(m, v);
    }
    public static ClientEventRouter createDispatcher(ClientMatchEventApplier g, ClientLobbyEventApplier l) {
        return new ClientEventRouter(g, l);
    }
    public static ClientLobbyController createLobbyController(
            ServerProxy proxy, ClientLobbyModel m) {
        return new DefaultClientLobbyController(proxy, m);
    }

    public static ClientMatchController createGameController(
            ServerProxy proxy, ClientMatchModel m, RoomId roomId
    ) {
        return new DefaultClientMatchController(proxy, m, roomId);
    }

    private static String runCommandLoop(
            CliClientView cli,
            ServerProxy serverProxy,
            ClientLobbyModel lobbyModel,
            ClientMatchModel gameModel,
            ClientLobbyController lobbyController
    ) {
        ClientMatchController gameController = null;

        while (true) {
            String line = cli.readLine("> ");
            if (line.isBlank()) {
                continue;
            }

            // Lifecycle: destroy when room is gone; create once when game begins.
            if (lobbyModel.getCurrentRoom() == null) {
                gameController = null;
            } else if (lobbyModel.isCurrentRoomInGame() && gameController == null) {
                gameController = createGameController(serverProxy, gameModel, lobbyModel.getCurrentRoom());
            }

            String[] parts = line.trim().split("\\s+");
            String command = parts[0].toLowerCase(Locale.ROOT);

            if (!isGloballyAllowed(command) && !allowedCommands(lobbyModel, gameModel).contains(command)) {
                cli.showError("Command not allowed right now. Allowed: "
                        + String.join(", ", allowedCommands(lobbyModel, gameModel)));
                continue;
            }

            try {
                if ("quit".equals(command) || "exit".equals(command)) {
                    return null;
                }

                if ("help".equals(command)) {
                    if (lobbyModel.isCurrentRoomInGame()) {
                        cli.renderGame(gameModel);
                    } else {
                        cli.renderLobby(lobbyModel);
                    }
                    continue;
                }

                boolean isJoinAttempt = "create".equals(command) || "join".equals(command);

                if (lobbyModel.isCurrentRoomInGame()) {
                    handleGameCommand(cli, gameController, parts);
                } else {
                    handleLobbyCommand(cli, lobbyModel, lobbyController, parts);
                }

                // After a create/join, the server may have rejected the
                // nickname for this room (regola B: same nick OK across
                // rooms, but unique inside a room). The error event is
                // asynchronous, so we wait briefly and check.
                if (isJoinAttempt) {
                    String newNick = handlePossibleNicknameRejection(cli, lobbyModel);
                    if (newNick != null) {
                        return newNick;
                    }
                }
            } catch (IllegalArgumentException ex) {
                cli.showError(ex.getMessage());
            }
        }
    }

    /**
     * After a create/join, the server may have replied with a
     * {@code LOBBY_ERROR} carrying "Player already in room: ...". The
     * event is asynchronous; we wait up to {@code client.join.ack.ms}
     * milliseconds (configured in {@code config.properties}) for it
     * to land in the model, and if it did, ask the user for a new
     * nickname so the caller can reconnect.
     *
     * @return the new nickname to retry the session with, or {@code null}
     *         if no rejection arrived (the command went through).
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
        cli.showInfo("Nickname already taken in that room. Please choose another one.");
        String newNickname = null;
        while (newNickname == null || newNickname.isBlank()) {
            newNickname = cli.readLine("New nickname: ");
        }
        return newNickname;
    }

    /**
     * Time to wait for an asynchronous lobby ack (success or error)
     * after a create/join command before returning control to the user.
     * Long enough for the round-trip on localhost; short enough that
     * the prompt does not feel sluggish. Configurable via
     * {@code client.join.ack.ms} in {@code config.properties}.
     */
    private static final long JOIN_ACK_WAIT_MS =
            ConfigLoader.getLong("client.join.ack.ms", 500);

    private static void handleLobbyCommand(
            ClientView view,
            ClientLobbyModel lobbyModel,
            ClientLobbyController lobbyController,
            String[] parts
    ) {
        String command = parts[0].toLowerCase(Locale.ROOT);
        RoomId currentRoom = lobbyModel.getCurrentRoom();

        switch (command) {
            case "refresh" -> lobbyController.refreshOpenRooms();
            case "create" -> {
                int min = ConfigLoader.getInt("room.players.min", 2);
                int max = ConfigLoader.getInt("room.players.max", 5);
                requireLength(parts, 2, "Usage: create <" + min + "-" + max + ">");
                lobbyController.createRoom(parseTargetPlayers(parts[1]));
            }
            case "join" -> {
                requireLength(parts, 2, "Usage: join <roomId>");
                lobbyController.joinRoom(new RoomId(parts[1]));
            }
            case "leave" -> {
                if (currentRoom == null) {
                    throw new IllegalArgumentException("You are not in a room.");
                }
                lobbyController.leaveRoom(currentRoom);
            }
            case "ready" -> {
                if (currentRoom == null) {
                    throw new IllegalArgumentException("You are not in a room.");
                }
                boolean target = parseReadyFlag(parts, lobbyModel.isCurrentUserReady());
                lobbyController.setReady(currentRoom, target);
            }
            case "start" -> {
                if (currentRoom == null) {
                    throw new IllegalArgumentException("You are not in a room.");
                }
                lobbyController.startRoom(currentRoom);
            }
            default -> view.showError("Unknown lobby command.");
        }
    }

    private static void handleGameCommand(
            ClientView view,
            ClientMatchController gameController,
            String[] parts
    ) {
        String command = parts[0].toLowerCase(Locale.ROOT);

        switch (command) {
            case "color" -> {
                requireLength(parts, 2, "Usage: color <RED|BLUE|BLACK|YELLOW|WHITE>");
                gameController.chooseColor(Color.valueOf(parts[1].toUpperCase(Locale.ROOT)));
            }
            case "place" -> {
                requireLength(parts, 2, "Usage: place <tileIndex>");
                gameController.placeTotem(parseInt(parts[1], "tileIndex must be an integer."));
            }
            case "pick" -> {
                requireLength(parts, 3, "Usage: pick <cardName> <upper|lower>");
                boolean fromUpper = parseRow(parts[2]);
                gameController.pickCard("", parts[1], fromUpper);
            }
            case "extra-pick" -> {
                requireLength(parts, 2, "Usage: extra-pick <cardName>");
                gameController.pickExtraCard("", parts[1]);
            }
            case "end" -> gameController.endTurn();
            case "skip" -> gameController.skipExtraTurn();
            default -> view.showError("Unknown game command.");
        }
    }

    private static Set<String> allowedCommands(ClientLobbyModel lobbyModel, ClientMatchModel gameModel) {
        if (lobbyModel.getCurrentRoom() == null) {
            return Set.of("create", "join", "refresh");
        }
        if (!lobbyModel.isCurrentRoomInGame()) {
            Set<String> base = Set.of("leave", "ready", "refresh", "start");
            if (lobbyModel.canCurrentHostStartRoom()) {
                return base;
            }
            return Set.of("leave", "ready", "refresh");
        }
        return switch (gameModel.getInteractionState()) {
            case CHOOSING_COLOR -> Set.of("color");
            case PLACE_TOTEM -> Set.of("place");
            case TURN_ACTION -> Set.of("pick", "end");
            case EXTRA_TURN_ACTION -> Set.of("extra-pick", "skip");
            case WAITING, GAME_ENDED -> Set.of();
        };
    }

    private static boolean isGloballyAllowed(String command) {
        return "help".equals(command) || "quit".equals(command) || "exit".equals(command);
    }

    private static boolean parseReadyFlag(String[] parts, boolean currentlyReady) {
        if (parts.length == 1) {
            return !currentlyReady;
        }
        return switch (parts[1].toLowerCase(Locale.ROOT)) {
            case "on", "true", "1" -> true;
            case "off", "false", "0" -> false;
            default -> throw new IllegalArgumentException("Usage: ready [on|off]");
        };
    }

    /**
     * Parses the {@code targetPlayers} argument of the {@code create} CLI
     * command. Valid range is 2..5 (the only inputs the protocol accepts);
     * any other value triggers an {@link IllegalArgumentException} so the
     * surrounding catch block in the command loop can show the error to
     * the user.
     */
    private static int parseTargetPlayers(String raw) {
        int min = ConfigLoader.getInt("room.players.min", 2);
        int max = ConfigLoader.getInt("room.players.max", 5);
        String error = "Player count must be between " + min + " and " + max + ".";
        int value = parseInt(raw, error);
        if (value < min || value > max) {
            throw new IllegalArgumentException(error);
        }
        return value;
    }

    private static int parseInt(String raw, String errorMessage) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(errorMessage);
        }
    }

    private static boolean parseRow(String raw) {
        String normalized = raw.toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "upper", "up", "u" -> true;
            case "lower", "low", "l" -> false;
            default -> throw new IllegalArgumentException("Row must be upper or lower.");
        };
    }

    private static void requireLength(String[] parts, int minLength, String usage) {
        if (parts.length < minLength) {
            throw new IllegalArgumentException(usage);
        }
    }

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
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress())
                        return addr.getHostAddress();
                }
            }
        } catch (SocketException ignored) {}
        try { return InetAddress.getLocalHost().getHostAddress(); }
        catch (UnknownHostException ignored) { return "localhost"; }
    }
}
