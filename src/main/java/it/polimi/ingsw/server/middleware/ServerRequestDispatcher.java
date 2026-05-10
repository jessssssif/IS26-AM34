package it.polimi.ingsw.server.middleware;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.JoinRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.Action;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.function.Consumer;

/**
 * Single-source dispatcher for client → server requests.
 * <p>
 * <p>Both TCP ({@code TcpServerTransport}) and RMI
 * ({@code RmiServerTransport}) delegate here for protocol validation
 * and routing. The transport is responsible only for getting bytes
 * off the wire and producing a {@link NetworkRequest}; this class
 * does everything else.
 * <p>
 * <h3>Protocol validation</h3>
 * Every request is first parsed against the {@link Action} enum (the
 * single source of truth for legal verbs). Three things can go wrong:
 * <ol>
 *   <li><strong>Unknown verb</strong> — {@link Action#fromWire(String)}
 *       returns empty. Rejected with a {@code Protocol error: unknown
 *       action ...} message.</li>
 *   <li><strong>Wrong scope</strong> — the action is parsed but its
 *       declared scope does not match the branch reached. Rejected.</li>
 *   <li><strong>Malformed payload</strong> — required envelope or
 *       payload fields are missing. Rejected with the precise field
 *       name from {@link Action#validate(NetworkRequest)}.</li>
 * </ol>
 * In all three cases the request never reaches {@link LobbyService} or
 * {@link ServerControllerApi}: the misbehaving client cannot affect
 * other players' state through bad input alone. Game-rules legality
 * (e.g. "is it your turn") remains the responsibility of the phase
 * controllers and is not checked here.
 * <p>
 * <h3>Thread pool</h3>
 * Every dispatched request is submitted to {@link ServerExecutor}, so
 * the transport read loop never blocks on game logic.
 * <p>
 * <h3>Concurrency of downstream calls</h3>
 * Lobby calls are routed through {@link LobbyService}, whose mutators
 * are synchronised on the room itself ({@code GameRoomContext}) and
 * thus thread-safe under concurrent submissions. Match calls are
 * routed through {@link ServerControllerApi}; the routing
 * implementation ({@code RoomScopedServerController}) acquires the
 * per-room {@link it.polimi.ingsw.game.controller.GameStateController
 * GameStateController} monitor before delegating, so two concurrent
 * player actions in the same room are serialised.
 */
public class ServerRequestDispatcher {

    private static final Logger LOGGER = Logger.getLogger(ServerRequestDispatcher.class.getName());

    private static final ObjectMapper JACKSON = new ObjectMapper();

    private final ServerConnectionRegistry connectionRegistry;
    private final LobbyService lobbyService;
    private final ServerControllerApi controllerApi;
    private final ServerExecutor executor;

    public ServerRequestDispatcher(
            ServerConnectionRegistry connectionRegistry,
            LobbyService lobbyService,
            ServerControllerApi controllerApi,
            ServerExecutor executor
    ) {
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry, "connectionRegistry");
        this.lobbyService = Objects.requireNonNull(lobbyService, "lobbyService");
        this.controllerApi = Objects.requireNonNull(controllerApi, "controllerApi");
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    // ── Action classification ─────────────────────────────────────────

    /**
     * Convenience helper for transports that want to know upfront
     * whether the request is lobby-scoped or match-scoped before
     * calling {@link #dispatch}/{@link #submitAsync}. Returns
     * {@code true} only for valid lobby-scoped verbs; unknown verbs
     * and match verbs both return {@code false}.
     */
    public static boolean isLobbyAction(String wireAction) {
        return Action.fromWire(wireAction)
                .map(a -> a.scope() == Action.Scope.LOBBY)
                .orElse(false);
    }

    // ── Public dispatch ───────────────────────────────────────────────

    /**
     * Synchronous dispatch (used by tests and by transports that
     * already run on a worker thread). Throws
     * {@link IllegalArgumentException} on protocol violations
     * (unknown verb, missing fields, wrong scope). For asynchronous
     * dispatch use
     * {@link #submitAsync(ConnectionId, String, NetworkRequest, Consumer)}.
     */
    public void dispatch(ConnectionId connectionId, String nickname,
                         NetworkRequest request) {
        if (request == null) throw new IllegalArgumentException("request cannot be null");

        Action action = parseOrReject(request.action());
        rejectIfInvalid(action, request);

        // Single line per request: enough to track flow in production
        // logs without flooding. Lobby actions print the connectionId
        // (no nickname yet); match actions print the nickname.
        LOGGER.info(() -> "[Dispatch] " + action.name()
                + (action.scope() == Action.Scope.LOBBY
                        ? " conn=" + connectionId.value()
                        : " nick=" + nickname));

        switch (action.scope()) {
            case LOBBY -> dispatchLobby(connectionId, nickname, action, request);
            case MATCH -> dispatchRoom(nickname, action, request);
        }
    }

    /**
     * Submits the dispatch on the shared executor. Any dispatch
     * exception (including protocol-validation rejections) is
     * forwarded to {@code errorSink} so the transport can push an
     * {@code ERROR} event back to the client.
     */
    public void submitAsync(
            ConnectionId connectionId,
            String nickname,
            NetworkRequest request,
            Consumer<String> errorSink
    ) {
        executor.getExecutor().submit(() -> {
            try {
                dispatch(connectionId, nickname, request);
            } catch (Exception ex) {
                if (errorSink != null) {
                    errorSink.accept(ex.getMessage() == null ? ex.toString() : ex.getMessage());
                }
            }
        });
    }

    // ── Validation ────────────────────────────────────────────────────

    /**
     * Parses the wire verb to an {@link Action} or throws an
     * {@code IllegalArgumentException} pinpointing the unknown value.
     */
    private static Action parseOrReject(String wireAction) {
        Optional<Action> parsed = Action.fromWire(wireAction);
        if (parsed.isEmpty()) {
            throw new IllegalArgumentException(
                    "Protocol error: unknown action '" + wireAction + "'");
        }
        return parsed.get();
    }

    /**
     * Validates the envelope and payload of {@code request} against
     * the {@code action}'s contract. Throws on the first failure with
     * a message that names the missing field.
     */
    private static void rejectIfInvalid(Action action, NetworkRequest request) {
        Optional<String> error = action.validate(request);
        if (error.isPresent()) {
            throw new IllegalArgumentException("Protocol error: " + error.get());
        }
    }

    // ── Lobby ─────────────────────────────────────────────────────────

    private void dispatchLobby(ConnectionId connectionId, String nickname,
                               Action action, NetworkRequest request) {
        Map<String, Object> payload = payloadOf(request);
        switch (action) {
            case CREATE_ROOM -> {
                int target = requireInt(payload, "targetPlayers");
                RoomId roomId = lobbyService.createRoom(
                        new CreateRoomRequest(nickname, target));
                if (roomId != null) {
                    connectionRegistry.bindRoom(connectionId, roomId);
                }
            }
            case JOIN_ROOM -> {
                RoomId roomId = request.roomId();
                boolean joined = lobbyService.joinRoom(new JoinRoomRequest(nickname, roomId));
                if (joined) {
                    connectionRegistry.bindRoom(connectionId, roomId);
                }
            }
            case LEAVE_ROOM -> {
                RoomId roomId = request.roomId();
                boolean left = lobbyService.leaveRoom(nickname, roomId);
                if (left) {
                    connectionRegistry.unbindRoom(connectionId, roomId);
                }
            }
            case MARK_READY -> lobbyService.markReady(
                    nickname, request.roomId(), requireBoolean(payload, "ready"));
            case START_ROOM -> lobbyService.startRoom(nickname, request.roomId());
            case LIST_OPEN_ROOMS -> connectionRegistry.getSink(connectionId).ifPresent(sink ->
                    sink.pushEvent(new NetworkEvent(
                            "ROOM_LIST", nickname, null,
                            Map.of("rooms", lobbyService.listOpenRooms()))));
            default -> throw new IllegalArgumentException(
                    "Protocol error: action " + action + " is not lobby-scoped");
        }
    }

    // ── Match ─────────────────────────────────────────────────────────

    private void dispatchRoom(String nickname, Action action, NetworkRequest request) {
        Map<String, Object> payload = payloadOf(request);
        switch (action) {
            case COLOR_CHOICE -> controllerApi.handleColorChoice(
                    nickname,
                    Color.valueOf(requireString(payload, "color").toUpperCase(Locale.ROOT)));
            case PLACE_TOTEM -> controllerApi.handleTotemPlacement(
                    nickname, asOfferCardStub(requireInt(payload, "tileIndex")));
            case PICK_CARD -> controllerApi.handleCardPick(
                    nickname,
                    asCard(payload),
                    requireBoolean(payload, "fromUpperRow"));
            case EXTRA_CARD_PICK -> controllerApi.handleExtraCardPick(
                    nickname, asCard(payload));
            case END_TURN -> controllerApi.handleTurnEnd(nickname);
            case SKIP_EXTRA_TURN -> controllerApi.handleExtraTurnSkip(nickname);
            case RECONNECT -> {
                boolean success = lobbyService.reconnect(nickname, request.roomId());
                if (!success) {
                    throw new IllegalStateException("Reconnection failed: no disconnected session found.");
                }
            }
            default -> throw new IllegalArgumentException(
                    "Protocol error: action " + action + " is not match-scoped");
        }
    }

    // ── Payload coercion ──────────────────────────────────────────────

    private static Map<String, Object> payloadOf(NetworkRequest request) {
        return request.payload() == null ? Map.of() : request.payload();
    }

    private static int requireInt(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        try {
            return ((Number) value).intValue();
        } catch (ClassCastException | NullPointerException ex) {
            throw new IllegalArgumentException(
                    "Protocol error: payload field '" + key + "' must be an integer");
        }
    }

    /**
     * Asserts that {@code payload[key]} is a non-blank string and
     * returns it. Companion to {@link #requireInt} and
     * {@link #requireBoolean}; the key parameter is generic by
     * design even though current call sites pass a single literal.
     */
    @SuppressWarnings("SameParameterValue")
    private static String requireString(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        try {
            String s = (String) value;
            if (s == null || s.isBlank()) {
                throw new IllegalArgumentException(
                        "Protocol error: payload field '" + key + "' must be a non-empty string");
            }
            return s;
        } catch (ClassCastException ex) {
            throw new IllegalArgumentException(
                    "Protocol error: payload field '" + key + "' must be a non-empty string");
        }
    }

    private static boolean requireBoolean(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        try {
            return (Boolean) value;
        } catch (ClassCastException | NullPointerException ex) {
            throw new IllegalArgumentException(
                    "Protocol error: payload field '" + key + "' must be a boolean");
        }
    }

    /**
     * Resolves the {@link Card} referenced by either {@code card}
     * (full serialised object — RMI fast path) or {@code cardName}
     * (compact form used by TCP). Existence of {@code cardName} is
     * already guaranteed by {@link Action#validate(NetworkRequest)}
     * for {@code PICK_CARD}/{@code EXTRA_CARD_PICK}.
     */
    @SuppressWarnings("unused")
    private static Card asCard(Map<String, Object> payload) {
        Object raw = payload.get("card");
        if (raw != null) {
            try {
                return (Card) raw;
            } catch (ClassCastException notACard) {
                // Fall through to JSON-shape handling.
            }
            try {
                return JACKSON.convertValue(raw, Card.class);
            } catch (Exception ignored) {
                // Fall through to cardName.
            }
        }
        Object name = payload.get("cardName");
        try {
            String s = (String) name;
            if (s != null && !s.isBlank()) {
                // Position is optional on the wire (older clients omit it,
                // and tests that drive the dispatcher directly may too).
                // When present, GameStateController.resolveCard uses it as
                // the authoritative identifier — see its javadoc.
                int position = 0;
                Object rawPosition = payload.get("position");
                if (rawPosition instanceof Number n) {
                    position = n.intValue();
                }
                return new CardStub(s, position);
            }
        } catch (ClassCastException ignored) {
            // Fall through to error.
        }
        throw new IllegalArgumentException(
                "Protocol error: PICK_CARD/EXTRA_CARD_PICK requires either 'card' or 'cardName'");
    }

    /**
     * Builds a lightweight {@link OfferCard} stub carrying only the
     * {@code letterOrder} field; {@code GameStateController.resolveOfferCard}
     * uses that field to find the real tile in the dashboard's offer trace.
     * The other constructor arguments are placeholders — they are never read
     * because the resolved object replaces the stub before any game-state
     * mutation happens.
     */
    private static OfferCard asOfferCardStub(int tileIndex) {
        return new OfferCard(
                Color.WHITE, // placeholder
                0, // placeholder food
                tileIndex, // letterOrder — the only field that matters here
                0, // placeholder picksFromLower
                0); // placeholder picksFromUpper
    }
}
