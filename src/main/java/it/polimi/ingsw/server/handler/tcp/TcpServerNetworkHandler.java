package it.polimi.ingsw.server.handler.tcp;

import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.JoinRoomRequest;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.shared.handler.tcp.TcpMessageCodec;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerNetworkHandler;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * TCP implementation of server network handler.
 */
public class TcpServerNetworkHandler implements ServerNetworkHandler {

    private final ServerConnectionRegistry connectionRegistry;
    private final LobbyService lobbyService;
    private final ServerControllerApi serverControllerApi;
    private final TcpMessageCodec codec;

    private final Map<ConnectionId, TcpClientSession> sessions = new ConcurrentHashMap<>();
    private final AtomicLong connectionCounter = new AtomicLong(0);

    private volatile boolean running;
    private ServerSocket serverSocket;
    private Thread acceptThread;

    public TcpServerNetworkHandler(
            ServerConnectionRegistry connectionRegistry,
            LobbyService lobbyService,
            ServerControllerApi serverControllerApi,
            TcpMessageCodec codec
    ) {
        this.connectionRegistry = Objects.requireNonNull(
                connectionRegistry,
                "connectionRegistry cannot be null"
        );
        this.lobbyService = Objects.requireNonNull(lobbyService, "lobbyService cannot be null");
        this.serverControllerApi = Objects.requireNonNull(
                serverControllerApi,
                "serverControllerApi cannot be null"
        );
        this.codec = Objects.requireNonNull(codec, "codec cannot be null");
    }

    @Override
    public void start(int portOrRegistryPort) {
        if (portOrRegistryPort <= 0) {
            throw new IllegalArgumentException("port must be positive");
        }
        if (running) {
            return;
        }
        try {
            this.serverSocket = new ServerSocket(portOrRegistryPort);
            this.running = true;
            this.acceptThread = new Thread(this::acceptLoop, "tcp-server-accept-loop");
            this.acceptThread.setDaemon(true);
            this.acceptThread.start();
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to start TCP server handler", ex);
        }
    }

    @Override
    public void stop() {
        running = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // noop
            }
        }
        for (ConnectionId connectionId : List.copyOf(sessions.keySet())) {
            unregisterClient(connectionId);
        }
        if (acceptThread != null && Thread.currentThread() != acceptThread) {
            try {
                acceptThread.join(200);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
        acceptThread = null;
        serverSocket = null;
    }

    @Override
    public void registerClient(
            ConnectionId connectionId,
            String nickname,
            ClientEventSink eventSink,
            TransportType transportType
    ) {
        connectionRegistry.register(connectionId, nickname, eventSink, transportType);
    }

    @Override
    public void unregisterClient(ConnectionId connectionId) {
        connectionRegistry.unregister(connectionId);
        TcpClientSession session = sessions.remove(connectionId);
        if (session != null) {
            session.close();
        }
    }

    @Override
    public void attachClientToRoom(String nickname, RoomId roomId) {
        connectionRegistry.bindRoom(nickname, roomId);
    }

    @Override
    public void detachClientFromRoom(String nickname, RoomId roomId) {
        connectionRegistry.unbindRoom(nickname, roomId);
    }

    @Override
    public void handleLobbyRequest(ConnectionId connectionId, NetworkRequest request) {
        Objects.requireNonNull(connectionId, "connectionId cannot be null");
        Objects.requireNonNull(request, "request cannot be null");
        String action = normalizedAction(request.action());
        String nickname = resolveNickname(connectionId, request.nickname());
        Map<String, Object> payload = request.payload() == null ? Map.of() : request.payload();

        switch (action) {
            case "CREATE_ROOM" -> {
                int targetPlayers = intPayload(payload, "targetPlayers", "playerCount");
                RoomId roomId = lobbyService.createRoom(
                        new CreateRoomRequest(nickname, targetPlayers, TransportType.TCP)
                );
                attachClientToRoom(nickname, roomId);
            }
            case "JOIN_ROOM" -> {
                RoomId roomId = resolveRoomId(request, payload);
                lobbyService.joinRoom(new JoinRoomRequest(nickname, roomId));
                attachClientToRoom(nickname, roomId);
            }
            case "LEAVE_ROOM" -> {
                RoomId roomId = resolveRoomId(request, payload);
                lobbyService.leaveRoom(nickname, roomId);
                detachClientFromRoom(nickname, roomId);
            }
            case "MARK_READY" -> {
                RoomId roomId = resolveRoomId(request, payload);
                boolean ready = booleanPayload(payload, "ready", true);
                lobbyService.markReady(nickname, roomId, ready);
            }
            case "START_ROOM" -> {
                RoomId roomId = resolveRoomId(request, payload);
                lobbyService.startRoom(nickname, roomId);
            }
            case "LIST_OPEN_ROOMS" -> {
                List<?> rooms = lobbyService.listOpenRooms();
                connectionRegistry.getSink(nickname).ifPresent(sink -> sink.pushEvent(new NetworkEvent(
                        "ROOM_LIST",
                        nickname,
                        null,
                        Map.of("rooms", rooms)
                )));
            }
            default -> throw new IllegalArgumentException("Unsupported lobby action: " + action);
        }
    }

    public void acceptLoop() {
        while (running && serverSocket != null) {
            try {
                Socket socket = serverSocket.accept();
                ConnectionId connectionId = new ConnectionId(
                        "tcp-" + connectionCounter.incrementAndGet()
                );
                TcpClientSession session = new TcpClientSession(
                        connectionId,
                        socket,
                        codec,
                        rawLine -> handleIncomingLine(connectionId, rawLine),
                        () -> unregisterClient(connectionId)
                );
                sessions.put(connectionId, session);
                registerClient(connectionId, null, session, TransportType.TCP);
                session.startReadLoop();
            } catch (IOException ex) {
                if (running) {
                    throw new IllegalStateException("TCP accept loop failed", ex);
                }
                return;
            }
        }
    }

    public void handleIncomingLine(ConnectionId connectionId, String rawLine) {
        try {
            NetworkRequest request = codec.decodeRequest(rawLine);
            String action = normalizedAction(request.action());
            if (isLobbyAction(action)) {
                handleLobbyRequest(connectionId, request);
                return;
            }
            handleRoomRequest(connectionId, request.roomId(), request);
        } catch (Exception ex) {
            sendProtocolError(connectionId, ex.getMessage());
        }
    }

    @Override
    public void handleRoomRequest(ConnectionId connectionId, RoomId roomId, NetworkRequest request) {
        Objects.requireNonNull(connectionId, "connectionId cannot be null");
        Objects.requireNonNull(request, "request cannot be null");

        String action = normalizedAction(request.action());
        String nickname = resolveNickname(connectionId, request.nickname());
        Map<String, Object> payload = request.payload() == null ? Map.of() : request.payload();

        switch (action) {
            case "COLOR_CHOICE" -> serverControllerApi.handleColorChoice(
                    nickname,
                    Color.valueOf(stringPayload(payload, "color").toUpperCase(Locale.ROOT))
            );
            case "END_TURN" -> serverControllerApi.handleTurnEnd(nickname);
            case "EXTRA_TURN_SKIP", "SKIP_EXTRA_TURN" -> serverControllerApi.handleExtraTurnSkip(nickname);
            case "PLACE_TOTEM" -> {
                OfferCard offerCard = typedPayload(payload, "offerCard", OfferCard.class);
                serverControllerApi.handleTotemPlacement(nickname, offerCard);
            }
            case "PICK_CARD" -> {
                Card card = typedPayload(payload, "card", Card.class);
                boolean fromUpperRow = booleanPayload(payload, "fromUpperRow", true);
                serverControllerApi.handleCardPick(nickname, card, fromUpperRow);
            }
            case "EXTRA_CARD_PICK" -> {
                Card card = typedPayload(payload, "card", Card.class);
                serverControllerApi.handleExtraCardPick(nickname, card);
            }
            default -> throw new IllegalArgumentException("Unsupported room action: " + action);
        }
    }

    private static String normalizedAction(String action) {
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("request action cannot be blank");
        }
        return action.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isLobbyAction(String action) {
        return switch (action) {
            case "CREATE_ROOM", "JOIN_ROOM", "LEAVE_ROOM", "MARK_READY", "START_ROOM", "LIST_OPEN_ROOMS" -> true;
            default -> false;
        };
    }

    private String resolveNickname(ConnectionId connectionId, String requestedNickname) {
        String nickname = connectionRegistry.getNickname(connectionId).orElse(null);
        if (nickname == null) {
            if (requestedNickname == null || requestedNickname.isBlank()) {
                throw new IllegalArgumentException("Nickname must be provided on first request");
            }
            connectionRegistry.bindNickname(connectionId, requestedNickname);
            return requestedNickname;
        }
        if (requestedNickname != null && !requestedNickname.isBlank() && !nickname.equals(requestedNickname)) {
            throw new IllegalArgumentException("Nickname mismatch for current connection");
        }
        return nickname;
    }

    private static RoomId resolveRoomId(NetworkRequest request, Map<String, Object> payload) {
        if (request.roomId() != null) {
            return request.roomId();
        }
        Object value = payload.get("roomId");
        if (value instanceof String roomIdValue && !roomIdValue.isBlank()) {
            return new RoomId(roomIdValue);
        }
        throw new IllegalArgumentException("roomId is required for this action");
    }

    private static int intPayload(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object value = payload.get(key);
            if (value instanceof Number number) {
                return number.intValue();
            }
        }
        throw new IllegalArgumentException("Missing integer payload field: " + String.join("/", keys));
    }

    private static String stringPayload(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof String s && !s.isBlank()) {
            return s;
        }
        throw new IllegalArgumentException("Missing string payload field: " + key);
    }

    private static boolean booleanPayload(Map<String, Object> payload, String key, boolean defaultValue) {
        Object value = payload.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        throw new IllegalArgumentException("Invalid boolean payload field: " + key);
    }

    private static <T> T typedPayload(Map<String, Object> payload, String key, Class<T> expectedType) {
        Object value = payload.get(key);
        if (expectedType.isInstance(value)) {
            return expectedType.cast(value);
        }
        throw new IllegalArgumentException(
                "Missing typed payload field '" + key + "' (" + expectedType.getSimpleName()
                        + "); legacy JSON forms still need server-side resolution wiring"
        );
    }

    private void sendProtocolError(ConnectionId connectionId, String message) {
        String safeMessage = (message == null || message.isBlank()) ? "Invalid request" : message;
        connectionRegistry.getNickname(connectionId).ifPresentOrElse(
                nickname -> connectionRegistry.getSink(nickname).ifPresent(sink ->
                        sink.pushEvent(new NetworkEvent(
                                "ERROR",
                                nickname,
                                null,
                                Map.of("message", safeMessage)
                        ))),
                () -> {
                    TcpClientSession session = sessions.get(connectionId);
                    if (session != null) {
                        session.pushEvent(new NetworkEvent(
                                "ERROR",
                                null,
                                null,
                                Map.of("message", safeMessage)
                        ));
                    }
                }
        );
    }
}
