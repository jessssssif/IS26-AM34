package it.polimi.ingsw.server.handler.tcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.shared.handler.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.lobby.*;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.*;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * TCP implementation of {@link ServerNetworkHandler}.
 * <p>
 * <h3>Payload resolution</h3>
 * {@link #typedP} first tries a direct cast; if the value is a
 * {@code Map} (i.e. it arrived as a nested JSON object) it falls back to
 * Jackson's {@code convertValue}.  This resolves the former "legacy JSON
 * forms still need server-side resolution wiring" comment.
 * <p>
 * <h3>PLACE_TOTEM / PICK_CARD</h3>
 * Both actions accept a compact form (integer index or card name string) in
 * addition to the full serialised object.  A stub object carrying only the
 * identity field is created and passed to
 * {@link it.polimi.ingsw.game.controller.GameStateController}, which
 * resolves the real reference from the dashboard before delegating to
 * {@link it.polimi.ingsw.game.controller.phases.RoundController}.
 */
public class TcpServerNetworkHandler implements ServerNetworkHandler {

    private static final ObjectMapper JACKSON = new ObjectMapper();

    private final ServerConnectionRegistry connectionRegistry;
    private final LobbyService             lobbyService;
    private final ServerControllerApi      serverControllerApi;
    private final TcpMessageCodec          codec;

    private final Map<ConnectionId, TcpClientSession> sessions = new ConcurrentHashMap<>();
    private final AtomicLong connectionCounter = new AtomicLong(0);

    private volatile boolean running;
    private ServerSocket serverSocket;
    private Thread       acceptThread;

    public TcpServerNetworkHandler(
            ServerConnectionRegistry connectionRegistry,
            LobbyService lobbyService,
            ServerControllerApi serverControllerApi,
            TcpMessageCodec codec
    ) {
        this.connectionRegistry  = Objects.requireNonNull(connectionRegistry);
        this.lobbyService        = Objects.requireNonNull(lobbyService);
        this.serverControllerApi = Objects.requireNonNull(serverControllerApi);
        this.codec               = Objects.requireNonNull(codec);
    }

    @Override
    public void start(int port) {
        if (port <= 0) throw new IllegalArgumentException("port must be positive");
        if (running) return;
        try {
            this.serverSocket  = new ServerSocket(port);
            this.running       = true;
            this.acceptThread  = new Thread(this::acceptLoop, "tcp-accept");
            this.acceptThread.setDaemon(true);
            this.acceptThread.start();
            System.out.println("[TcpServerNetworkHandler] Listening on port " + port);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to start TCP handler", ex);
        }
    }

    @Override
    public void stop() {
        running = false;
        if (serverSocket != null) { try { serverSocket.close(); } catch (IOException ignored) {} }
        List.copyOf(sessions.keySet()).forEach(this::unregisterClient);
        if (acceptThread != null && Thread.currentThread() != acceptThread) {
            try { acceptThread.join(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    @Override
    public void registerClient(ConnectionId id, String nickname,
                               ClientEventSink sink, TransportType type) {
        connectionRegistry.register(id, nickname, sink, type);
    }

    @Override
    public void unregisterClient(ConnectionId id) {
        connectionRegistry.unregister(id);
        TcpClientSession s = sessions.remove(id);
        if (s != null) s.close();
    }

    @Override public void attachClientToRoom(String n, RoomId r)  { connectionRegistry.bindRoom(n, r); }
    @Override public void detachClientFromRoom(String n, RoomId r) { connectionRegistry.unbindRoom(n, r); }

    // ── Accept loop ────────────────────────────────────────────────────────

    public void acceptLoop() {
        while (running && serverSocket != null) {
            try {
                Socket socket = serverSocket.accept();
                ConnectionId id = new ConnectionId("tcp-" + connectionCounter.incrementAndGet());
                TcpClientSession session = new TcpClientSession(
                        id, socket, codec,
                        rawLine -> handleIncomingLine(id, rawLine),
                        () -> unregisterClient(id));
                sessions.put(id, session);
                registerClient(id, null, session, TransportType.TCP);
                session.startReadLoop();
            } catch (IOException ex) {
                if (running) System.err.println("[TCP] Accept error: " + ex.getMessage());
            }
        }
    }

    public void handleIncomingLine(ConnectionId id, String rawLine) {
        try {
            NetworkRequest request = codec.decodeRequest(rawLine);
            String action = normalised(request.action());
            if (isLobbyAction(action)) { handleLobbyRequest(id, request); return; }
            handleRoomRequest(id, request.roomId(), request);
        } catch (Exception ex) {
            sendError(id, ex.getMessage());
        }
    }

    // ── Lobby requests ─────────────────────────────────────────────────────

    @Override
    public void handleLobbyRequest(ConnectionId id, NetworkRequest request) {
        String action   = normalised(request.action());
        String nickname = resolveNickname(id, request.nickname());
        Map<String, Object> p = payload(request);

        switch (action) {
            case "CREATE_ROOM" -> {
                int target = intP(p, "targetPlayers", "playerCount");
                RoomId r = lobbyService.createRoom(new CreateRoomRequest(nickname, target, TransportType.TCP));
                attachClientToRoom(nickname, r);
            }
            case "JOIN_ROOM" -> {
                RoomId r = roomId(request, p);
                lobbyService.joinRoom(new JoinRoomRequest(nickname, r));
                attachClientToRoom(nickname, r);
            }
            case "LEAVE_ROOM"  -> { RoomId r=roomId(request,p); lobbyService.leaveRoom(nickname,r);  detachClientFromRoom(nickname,r); }
            case "MARK_READY"  -> lobbyService.markReady(nickname, roomId(request,p), boolP(p,"ready",true));
            case "START_ROOM"  -> lobbyService.startRoom(nickname, roomId(request,p));
            case "LIST_OPEN_ROOMS" -> {
                var rooms = lobbyService.listOpenRooms();
                connectionRegistry.getSink(nickname).ifPresent(s -> s.pushEvent(
                        new NetworkEvent("ROOM_LIST", nickname, null, Map.of("rooms", rooms))));
            }
            default -> throw new IllegalArgumentException("Unknown lobby action: " + action);
        }
    }

    // ── Room (in-game) requests ────────────────────────────────────────────

    @Override
    @SuppressWarnings("unused") // roomId mandatory by ServerNetworkHandler contract; server routes by nickname
    public void handleRoomRequest(ConnectionId id, RoomId roomId, NetworkRequest request) {
        String action   = normalised(request.action());
        String nickname = resolveNickname(id, request.nickname());
        Map<String, Object> p = payload(request);

        switch (action) {
            case "COLOR_CHOICE" ->
                    serverControllerApi.handleColorChoice(nickname,
                            Color.valueOf(strP(p, "color").toUpperCase(Locale.ROOT)));

            case "PLACE_TOTEM" -> {
                // Accept either a full OfferCard object or a compact tileIndex integer.
                // GameStateController.handleTotemPlacement resolves the real reference
                // from the dashboard OfferTrace using the letterOrder field.
                OfferCard oc = p.containsKey("offerCard")
                        ? typedP(p, "offerCard", OfferCard.class)
                        : new OfferCard(null, 0, intP(p, "tileIndex", "letterOrder"), 0, 0);
                serverControllerApi.handleTotemPlacement(nickname, oc);
            }

            case "PICK_CARD" -> {
                // Accept either a full Card object or a compact {cardName, fromUpperRow}.
                // GameStateController.handleCardPick resolves the real Card from the dashboard.
                boolean fromUpper = boolP(p, "fromUpperRow", true);
                Card card = p.containsKey("card")
                        ? typedP(p, "card", Card.class)
                        : new CardStub(strP(p, "cardName"));
                serverControllerApi.handleCardPick(nickname, card, fromUpper);
            }

            case "EXTRA_CARD_PICK" -> {
                Card card = p.containsKey("card")
                        ? typedP(p, "card", Card.class)
                        : new CardStub(strP(p, "cardName"));
                serverControllerApi.handleExtraCardPick(nickname, card);
            }

            case "END_TURN"                          -> serverControllerApi.handleTurnEnd(nickname);
            case "EXTRA_TURN_SKIP", "SKIP_EXTRA_TURN" -> serverControllerApi.handleExtraTurnSkip(nickname);
            default -> throw new IllegalArgumentException("Unknown room action: " + action);
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private static String normalised(String action) {
        if (action == null || action.isBlank())
            throw new IllegalArgumentException("request action cannot be blank");
        return action.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isLobbyAction(String a) {
        return switch (a) {
            case "CREATE_ROOM","JOIN_ROOM","LEAVE_ROOM","MARK_READY","START_ROOM","LIST_OPEN_ROOMS" -> true;
            default -> false;
        };
    }

    private String resolveNickname(ConnectionId id, String requested) {
        String registered = connectionRegistry.getNickname(id).orElse(null);
        if (registered == null) {
            if (requested == null || requested.isBlank())
                throw new IllegalArgumentException("Nickname required on first request");
            connectionRegistry.bindNickname(id, requested);
            return requested;
        }
        if (requested != null && !requested.isBlank() && !registered.equals(requested))
            throw new IllegalArgumentException("Nickname mismatch");
        return registered;
    }

    private static Map<String,Object> payload(NetworkRequest r) {
        return r.payload() == null ? Map.of() : r.payload();
    }

    private static RoomId roomId(NetworkRequest req, Map<String,Object> p) {
        if (req.roomId() != null) return req.roomId();
        Object v = p.get("roomId");
        if (v instanceof String s && !s.isBlank()) return new RoomId(s);
        throw new IllegalArgumentException("roomId required");
    }

    private static int intP(Map<String,Object> p, String... keys) {
        for (String k : keys) { Object v = p.get(k); if (v instanceof Number n) return n.intValue(); }
        throw new IllegalArgumentException("Missing int field: " + String.join("/", keys));
    }

    private static String strP(Map<String,Object> p, String key) {
        Object v = p.get(key);
        if (v instanceof String s && !s.isBlank()) return s;
        throw new IllegalArgumentException("Missing string field: " + key);
    }

    private static boolean boolP(Map<String,Object> p, String key, boolean def) {
        Object v = p.get(key);
        return v == null ? def : v instanceof Boolean b ? b : def;
    }

    /**
     * Resolves a typed value from the payload map.
     * First tries a direct cast; if the value is a {@link Map} (nested JSON object)
     * it falls back to Jackson {@code convertValue} to handle full serialised objects.
     */
    private static <T> T typedP(Map<String,Object> p, String key, Class<T> type) {
        Object v = p.get(key);
        if (type.isInstance(v)) return type.cast(v);
        if (v instanceof Map) {
            try { return JACKSON.convertValue(v, type); } catch (Exception ignored) {}
        }
        throw new IllegalArgumentException("Missing or unconvertible field '" + key + "' (" + type.getSimpleName() + ")");
    }

    private void sendError(ConnectionId id, String message) {
        String msg = (message == null || message.isBlank()) ? "Invalid request" : message;
        connectionRegistry.getNickname(id).ifPresentOrElse(
                nick -> connectionRegistry.getSink(nick).ifPresent(
                        s -> s.pushEvent(new NetworkEvent("ERROR", nick, null, Map.of("message", msg)))),
                () -> { TcpClientSession s = sessions.get(id);
                    if (s != null) s.pushEvent(new NetworkEvent("ERROR", null, null, Map.of("message", msg))); }
        );
    }
}
