package it.polimi.ingsw.server.middleware;

import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.JoinRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyController;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.Action;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.function.Consumer;

/**
 * Single dispatcher for client → server requests. Both TCP and RMI
 * transports delegate here for protocol validation and routing; the
 * transport only decodes a {@link NetworkRequest}.
 *
 * <p>Validation rejects unknown verbs, wrong scope, and malformed
 * payloads (precise field name from {@link Action#validate}). Game-rule
 * legality (e.g. "is it your turn") is enforced by the phase controllers.
 *
 * <p>Each request is submitted to {@link ServerExecutor} so the transport
 * read loop never blocks. Lobby mutators are synchronised on
 * {@code GameRoomContext}; match calls are serialised per-room via the
 * {@link it.polimi.ingsw.game.controller.GameStateController} monitor.
 *
 * @see ServerExecutor
 * @see it.polimi.ingsw.shared.protocol.Action
 * @see it.polimi.ingsw.shared.lobby.LobbyController
 * @see it.polimi.ingsw.shared.match.ServerControllerApi
 */
public class ServerRequestRouter {

    private static final Logger LOGGER = Logger.getLogger(ServerRequestRouter.class.getName());
    private final ServerConnectionRegistry connectionRegistry;
    private final LobbyController lobbyController;
    private final ServerControllerApi controllerApi;
    private final ServerExecutor executor;

    /**
     * @param connectionRegistry shared connection registry, used to resolve
     *                           sinks for {@code LIST_OPEN_ROOMS} replies and
     *                           {@code LOBBY_ERROR}s, and to track room bindings
     * @param lobbyController       handles {@link Action.Scope#LOBBY} verbs
     * @param controllerApi      handles {@link Action.Scope#MATCH} verbs
     * @param executor           shared pool {@link #submitAsync} submits work to
     * @throws NullPointerException if any argument is {@code null}
     */
    public ServerRequestRouter(
            ServerConnectionRegistry connectionRegistry,
            LobbyController lobbyController,
            ServerControllerApi controllerApi,
            ServerExecutor executor
    ) {
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry, "connectionRegistry");
        this.lobbyController = Objects.requireNonNull(lobbyController, "lobbyController");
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
     *
     * <p>Sequence: parse the verb via {@link #parseOrReject}, validate the
     * envelope/payload via {@link #rejectIfInvalid}, log one line, then
     * branch on {@link Action#scope()} to {@link #dispatchLobby} or
     * {@link #dispatchRoom}. This is the single place where a verb
     * is mapped to a domain call.
     *
     * @param connectionId the connection the request arrived on; used for
     *                      lobby replies/errors and room-binding bookkeeping
     * @param nickname      the connection's bound nickname
     * @param request       the decoded envelope
     * @throws IllegalArgumentException if {@code request} is {@code null},
     *         the verb is unrecognised, the request fails
     *         {@link Action#validate}, or {@code action} does not belong to
     *         the branch it is dispatched to (defensive — should not happen
     *         given {@code Action.scope()} is exhaustive)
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
     *
     * <p>This is the entry point both transports use: submitting here
     * rather than calling {@link #dispatch} directly keeps the transport's
     * read loop from blocking on game logic. Exceptions are logged at
     * {@code WARNING} with the full stack trace (not just the message) so
     * the originating call site is identifiable from server logs.
     *
     * @param connectionId connection the request arrived on
     * @param nickname     the connection's bound nickname
     * @param request      the decoded envelope
     * @param errorSink    receives a human-readable message if dispatch
     *                      throws; may be {@code null} to discard errors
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
                // Log full stack — message-only logging hides where the failure
                // came from (caller saw "Cannot invoke ..." with no idea which
                // call site was responsible).
                LOGGER.log(Level.WARNING,
                        "[Dispatch] uncaught exception on " + connectionId.value()
                                + " (nick=" + nickname + ")",
                        ex);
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

    /**
     * Handles a {@link Action.Scope#LOBBY}-scoped verb by delegating to
     * {@link LobbyController} and, for the room-membership verbs
     * ({@code CREATE_ROOM}, {@code JOIN_ROOM}, {@code LEAVE_ROOM}),
     * additionally updating this connection's room binding in
     * {@link ServerConnectionRegistry} on success.
     *
     * <p>{@code CREATE_ROOM} and {@code JOIN_ROOM} are rejected with a
     * {@code LOBBY_ERROR} (not an exception) if
     * {@link #isInLiveRoom(ConnectionId)} — a connection already in an open
     * room must leave it first. {@code LIST_OPEN_ROOMS} does not go through
     * {@code lobbyController}'s {@link it.polimi.ingsw.shared.lobby.LobbyView}; it replies directly on this
     * connection's sink with a {@code ROOM_LIST} event, since the request
     * is inherently a unicast query.
     *
     * @throws IllegalArgumentException if {@code action} is not actually
     *         lobby-scoped (defensive default branch — unreachable given
     *         {@link Action#scope()} is checked by the caller)
     */
    private void dispatchLobby(ConnectionId connectionId, String nickname,
                               Action action, NetworkRequest request) {
        Map<String, Object> payload = payloadOf(request);
        switch (action) {
            case CREATE_ROOM -> {
                if (isInLiveRoom(connectionId)) {
                    pushLobbyError(connectionId, nickname,
                            "You are already in a room. Leave it before creating another.");
                } else {
                    int target = requireInt(payload, "targetPlayers");
                    RoomId roomId = lobbyController.createRoom(
                            new CreateRoomRequest(nickname, target));
                    if (roomId != null) {
                        connectionRegistry.bindRoom(connectionId, roomId);
                    }
                }
            }
            case JOIN_ROOM -> {
                if (isInLiveRoom(connectionId)) {
                    pushLobbyError(connectionId, nickname,
                            "You are already in a room. Leave it before joining another.");
                } else {
                    RoomId roomId = request.roomId();
                    boolean joined = lobbyController.joinRoom(new JoinRoomRequest(nickname, roomId));
                    if (joined) {
                        connectionRegistry.bindRoom(connectionId, roomId);
                    }
                }
            }
            case LEAVE_ROOM -> {
                RoomId roomId = request.roomId();
                boolean left = lobbyController.leaveRoom(nickname, roomId);
                if (left) {
                    connectionRegistry.unbindRoom(connectionId, roomId);
                }
            }
            case MARK_READY -> lobbyController.markReady(
                    nickname, request.roomId(), requireBoolean(payload, "ready"));
            case START_ROOM -> lobbyController.startRoom(nickname, request.roomId());
            case LIST_OPEN_ROOMS -> connectionRegistry.getSink(connectionId).ifPresent(sink ->
                    sink.pushEvent(new NetworkResponse(
                            "ROOM_LIST", nickname, null,
                            Map.of("rooms", lobbyController.listOpenRooms()))));
            default -> throw new IllegalArgumentException(
                    "Protocol error: action " + action + " is not lobby-scoped");
        }
    }

    // ── Match ─────────────────────────────────────────────────────────

    /**
     * Handles a {@link Action.Scope#MATCH}-scoped verb by delegating to
     * {@link ServerControllerApi}, which resolves the calling player's room
     * and forwards to that room's {@code GameStateController} under its
     * monitor. Payload fields are coerced to typed domain values here
     * ({@code Color}, {@code OfferCard} stub, ints, booleans) before being
     * passed to the controller.
     *
     * <p>{@code RECONNECT} is the one verb not forwarded to
     * {@code controllerApi}: it goes through {@link LobbyController#reconnect},
     * and a {@code false} result is turned into an
     * {@link IllegalStateException} ("Reconnection failed: no disconnected
     * session found.") so the caller receives an {@code ERROR} event.
     *
     * @throws IllegalArgumentException if a required payload field is
     *         missing/mistyped (via {@link #requireInt}/{@link #requireString}/
     *         {@link #requireBoolean}), or if {@code action} is not
     *         actually match-scoped (defensive default branch)
     * @throws IllegalStateException if {@code RECONNECT} finds no
     *         disconnected session to resume
     */
    private void dispatchRoom(String nickname, Action action, NetworkRequest request) {
        Map<String, Object> payload = payloadOf(request);
        switch (action) {
            case COLOR_CHOICE -> controllerApi.handleColorChoice(
                    nickname,
                    Color.valueOf(requireString(payload, "color").toUpperCase(Locale.ROOT)));
            case PLACE_TOTEM -> controllerApi.handlePlaceTotem(
                    nickname, asOfferCardStub(requireInt(payload, "tileIndex")));
            case PICK_CARD -> controllerApi.handlePickCardByPosition(
                    nickname,
                    requireBoolean(payload, "fromUpperRow"),
                    requireInt(payload, "position"));
            case EXTRA_CARD_PICK -> controllerApi.handleExtraCardPickByPosition(
                    nickname, requireInt(payload, "position"));
            case END_TURN -> controllerApi.handleEndTurn(nickname);
            case SKIP_EXTRA_TURN -> controllerApi.handleSkipExtraTurn(nickname);
            case NEXT_ROUND_ACK -> controllerApi.handleNextRoundAck(nickname);
            case RECONNECT -> {
                boolean success = lobbyController.reconnect(nickname, request.roomId());
                if (!success) {
                    throw new IllegalStateException("Reconnection failed: no disconnected session found.");
                }
            }
            default -> throw new IllegalArgumentException(
                    "Protocol error: action " + action + " is not match-scoped");
        }
    }

    // ── Payload coercion ──────────────────────────────────────────────

    /** @return {@code request.payload()}, or {@link Map#of()} if it is {@code null} */
    private static Map<String, Object> payloadOf(NetworkRequest request) {
        return request.payload() == null ? Map.of() : request.payload();
    }

    /**
     * @return {@code payload.get(key)} coerced to {@code int}
     * @throws IllegalArgumentException if the value is missing or not a {@link Number}
     */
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
     * True if this connection is already bound to a room that is still open.
     * The binding can outlive the room (a finished match closes the room but
     * does not unbind), so liveness is re-checked against the open-room list —
     * otherwise a legitimate create after a game would be wrongly rejected.
     * Keyed by connection: only this connection's room binding is checked.
     */
    private boolean isInLiveRoom(ConnectionId connectionId) {
        RoomId bound = connectionRegistry.getRoomOf(connectionId).orElse(null);
        if (bound == null) return false;
        return lobbyController.listOpenRooms().stream()
                .anyMatch(room -> room.roomId().equals(bound));
    }

    /**
     * Pushes a {@code LOBBY_ERROR} event to {@code connectionId}'s sink, if
     * one is registered. Used for protocol-level lobby rejections that are
     * not exceptions (e.g. "already in a room") and therefore don't go
     * through {@link #submitAsync}'s {@code errorSink}.
     */
    private void pushLobbyError(ConnectionId connectionId, String nickname, String message) {
        connectionRegistry.getSink(connectionId).ifPresent(sink ->
                sink.pushEvent(new NetworkResponse("LOBBY_ERROR", nickname, null,
                        Map.of("message", message))));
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

    /**
     * @return {@code payload.get(key)} coerced to {@code boolean}
     * @throws IllegalArgumentException if the value is missing or not a {@link Boolean}
     */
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
