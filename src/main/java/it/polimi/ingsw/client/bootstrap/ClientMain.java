package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.handler.ClientEventDispatcher;
import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.client.handler.rmi.RmiClientNetworkHandler;
import it.polimi.ingsw.client.handler.tcp.TcpClientNetworkHandler;
import it.polimi.ingsw.client.lobby.*;
import it.polimi.ingsw.client.match.*;
import it.polimi.ingsw.client.view.*;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.handler.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.protocol.*;

import java.net.*;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
        CliClientView cli = new CliClientView();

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
            String t = cli.readLine("Protocol (tcp/rmi) : ");
            if ("rmi".equalsIgnoreCase(t)) { transport = TransportType.RMI; port = 1099; }
            String h = cli.readLine("Host [localhost]: "); if (!h.isBlank()) host = h;
            String p = cli.readLine("Port [" + port + "]: "); if (!p.isBlank()) port = Integer.parseInt(p);
            nickname = cli.readLine("Nickname: ");
            if (nickname == null || nickname.isBlank()) {
                nickname = "Player_" + (int)(Math.random() * 1000);
            }
        }

        if (transport == TransportType.RMI) {
            String callbackAddr = detectCallbackAddress(host);
            System.setProperty("java.rmi.server.hostname", callbackAddr);
            System.out.println("[Client] RMI callback address: " + callbackAddr);
        }

        ClientView view = cli;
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

        try {
            runCommandLoop(cli, view, networkHandler, lobbyModel, gameModel, lobbyController);
        } finally {
            networkHandler.disconnect();
        }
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

    public static ClientController createGameController(
            ClientNetworkHandler h, ClientModel m, RoomId roomId
    ) {
        return new DefaultClientController(h, m, roomId);
    }

    private static void runCommandLoop(
            CliClientView cli,
            ClientView view,
            ClientNetworkHandler networkHandler,
            ClientLobbyModel lobbyModel,
            ClientModel gameModel,
            ClientLobbyController lobbyController
    ) {
        ClientController gameController = null;

        while (true) {
            String line = cli.readLine("> ");
            if (line.isBlank()) {
                continue;
            }

            // Lifecycle: destroy when room is gone; create once when game begins.
            if (lobbyModel.getCurrentRoom() == null) {
                gameController = null;
            } else if (lobbyModel.isCurrentRoomInGame() && gameController == null) {
                gameController = createGameController(networkHandler, gameModel, lobbyModel.getCurrentRoom());
            }

            String[] parts = line.trim().split("\\s+");
            String command = parts[0].toLowerCase(Locale.ROOT);

            if (!isGloballyAllowed(command) && !allowedCommands(lobbyModel, gameModel).contains(command)) {
                view.showError("Command not allowed right now. Allowed: "
                        + String.join(", ", allowedCommands(lobbyModel, gameModel)));
                continue;
            }

            try {
                if ("quit".equals(command) || "exit".equals(command)) {
                    return;
                }

                if ("help".equals(command)) {
                    if (lobbyModel.isCurrentRoomInGame()) {
                        view.renderGame(gameModel);
                    } else {
                        view.renderLobby(lobbyModel);
                    }
                    continue;
                }

                if (lobbyModel.isCurrentRoomInGame()) {
                    handleGameCommand(view, gameController, parts);
                } else {
                    handleLobbyCommand(view, lobbyModel, lobbyController, parts);
                }
            } catch (IllegalArgumentException ex) {
                view.showError(ex.getMessage());
            }
        }
    }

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
                requireLength(parts, 2, "Usage: create <2-5>");
                lobbyController.createRoom(parseIntInRange(parts[1], 2, 5, "Player count must be between 2 and 5."));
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
            ClientController gameController,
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

    private static Set<String> allowedCommands(ClientLobbyModel lobbyModel, ClientModel gameModel) {
        if (!lobbyModel.isInRoom()) {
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

    private static int parseIntInRange(String raw, int min, int max, String errorMessage) {
        int value = parseInt(raw, errorMessage);
        if (value < min || value > max) {
            throw new IllegalArgumentException(errorMessage);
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
            while (ifaces != null && ifaces.hasMoreElements()) {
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
