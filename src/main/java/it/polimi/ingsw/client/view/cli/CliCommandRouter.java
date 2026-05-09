package it.polimi.ingsw.client.view.cli;

import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.client.view.CliClientView;
import it.polimi.ingsw.client.view.ClientView;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Comparator;
import java.util.HashMap;

/**
 * CLI-only adapter from raw input strings to controller calls.
 *
 * <p>This class is the bridge between the textual interface and the
 * UI-agnostic {@link ClientLobbyController} / {@link ClientMatchController}.
 * Everything CLI-specific — string parsing, command-allowed-now
 * checks, "show ..." inspection commands, contextual shortcuts
 * (bare colour name in CHOOSING_COLOR) — lives here. A future
 * JavaFX layer will not use this class: it will call the controllers
 * directly from button handlers.
 *
 * <p>Inputs come from the CLI's {@code readLine}, outputs flow
 * through:
 * <ul>
 *   <li>the {@link ClientLobbyController} / {@link ClientMatchController}
 *       for actions that go to the server</li>
 *   <li>the {@link InfoListener} (which is the same {@code CliClientView}
 *       in production) for inspect commands and usage errors</li>
 * </ul>
 *
 * <p>The router does <em>not</em> render the model — model changes
 * trigger the View through the Observer pattern (see {@code ClientMain.connectAndRunSession}).
 */
public class CliCommandRouter {

    private final InfoListener info;
    private final ClientView view;          // for inspect commands ("show ...") that print multi-line
    private final ClientLobbyModel lobbyModel;
    private final ClientMatchModel gameModel;
    private final ClientLobbyController lobbyController;

    public CliCommandRouter(
            InfoListener info,
            ClientView view,
            ClientLobbyModel lobbyModel,
            ClientMatchModel gameModel,
            ClientLobbyController lobbyController
    ) {
        this.info = info;
        this.view = view;
        this.lobbyModel = lobbyModel;
        this.gameModel = gameModel;
        this.lobbyController = lobbyController;
    }

    /**
     * Result of dispatching one command line. The caller reacts via
     * {@link #accept(Handler)} (Visitor pattern): each subtype calls
     * the matching handler method, which is the standard OO way to
     * discriminate without runtime type checks.
     *
     * <p>Subtypes:
     * <ul>
     *   <li>{@code Continue} → keep looping</li>
     *   <li>{@code Shutdown} → user typed quit/exit</li>
     *   <li>{@code JoinAttempt} → the user just typed create/join;
     *       caller may need to handle a delayed nickname rejection</li>
     * </ul>
     */
    public sealed interface Result {
        /** Visitor for {@link Result} — one method per subtype. */
        interface Handler {
            void onContinue();
            void onShutdown();
            void onJoinAttempt();
        }

        /** Dispatches this result to the matching {@link Handler} method. */
        void accept(Handler handler);

        record Continue() implements Result {
            @Override public void accept(Handler h) { h.onContinue(); }
        }
        record Shutdown() implements Result {
            @Override public void accept(Handler h) { h.onShutdown(); }
        }
        record JoinAttempt() implements Result {
            @Override public void accept(Handler h) { h.onJoinAttempt(); }
        }
    }

    /**
     * Dispatch a single command line. Returns a {@link Result} the
     * caller (typically {@code ClientMain.runCommandLoop}) acts on.
     *
     * @param line              raw user input
     * @param currentController the in-game controller, or {@code null}
     *                          when no game is in progress
     */
    public Result handle(String line, ClientMatchController currentController) {
        if (line == null || line.isBlank()) return new Result.Continue();
        String[] parts = line.trim().split("\\s+");

        // Contextual shortcut: bare colour name (e.g. "RED") during
        // CHOOSING_COLOR is rewritten to "color RED".
        if (lobbyModel.isCurrentRoomInGame()
                && gameModel.getInteractionState() == ClientMatchModel.InteractionState.CHOOSING_COLOR
                && parts.length == 1
                && isColorName(parts[0])) {
            parts = new String[]{"color", parts[0]};
        }

        String command = parts[0].toLowerCase(Locale.ROOT);

        if (!isGloballyAllowed(command)
                && !allowedCommands().contains(command)) {
            info.onError("Command not allowed right now. Allowed: "
                    + String.join(", ", allowedCommands()));
            return new Result.Continue();
        }

        try {
            return dispatch(command, parts, currentController);
        } catch (IllegalArgumentException ex) {
            info.onError(ex.getMessage());
            return new Result.Continue();
        }
    }

    private Result dispatch(String command, String[] parts, ClientMatchController gameController) {
        if ("quit".equals(command) || "exit".equals(command)) {
            return new Result.Shutdown();
        }
        if ("help".equals(command)) {
            // Re-render whatever screen is current. The view pulls from
            // the model; nothing to push here.
            if (lobbyModel.isCurrentRoomInGame()) {
                view.renderGame(gameModel);
            } else {
                view.renderLobby(lobbyModel);
            }
            return new Result.Continue();
        }

        boolean isJoinAttempt = "create".equals(command) || "join".equals(command);

        if (lobbyModel.isCurrentRoomInGame()) {
            handleGameCommand(gameController, parts);
        } else {
            handleLobbyCommand(parts);
        }

        return isJoinAttempt ? new Result.JoinAttempt() : new Result.Continue();
    }

    // ── Lobby commands ─────────────────────────────────────────────────────

    private void handleLobbyCommand(String[] parts) {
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
            default -> info.onError("Unknown lobby command.");
        }
    }

    // ── Game commands ──────────────────────────────────────────────────────

    private void handleGameCommand(ClientMatchController gameController, String[] parts) {
        String command = parts[0].toLowerCase(Locale.ROOT);

        switch (command) {
            case "color" -> {
                requireLength(parts, 2, "Usage: color <RED|BLUE|BLACK|YELLOW|WHITE>");
                gameController.chooseColor(Color.valueOf(parts[1].toUpperCase(Locale.ROOT)));
            }
            case "place" -> {
                requireLength(parts, 2, "Usage: place <letterOrder> "
                        + "(use \"show tiles\" to see your options).");
                gameController.placeTotem(parseInt(parts[1], "letterOrder must be an integer."));
            }
            case "pick" -> {
                requireLength(parts, 3,
                        "Usage: pick <upper|lower> <position>  "
                                + "(e.g. \"pick upper 1\" — see \"show upper\" / \"show lower\").");
                gameController.pickCardByPosition(parseRow(parts[1]),
                        parseInt(parts[2], "position must be an integer."));
            }
            case "extra-pick" -> {
                requireLength(parts, 3, "Usage: extra-pick <upper|lower> <position>");
                gameController.pickExtraCardByPosition(parseRow(parts[1]),
                        parseInt(parts[2], "position must be an integer."));
            }
            case "end" -> gameController.endTurn();
            case "skip" -> gameController.skipExtraTurn();
            case "leave" -> {
                RoomId currentRoom = lobbyModel.getCurrentRoom();
                if (currentRoom == null) {
                    throw new IllegalArgumentException("You are not in a room.");
                }
                lobbyController.leaveRoom(currentRoom);
            }
            case "show" -> {
                requireLength(parts, 2, "Usage: show <upper|lower|tiles|me|leaderboard|<nickname>>");
                handleShowCommand(parts[1]);
            }
            case "me" -> handleShowCommand("me");
            default -> info.onError("Unknown game command.");
        }
    }

    /**
     * Read-only inspect commands. Multi-line output goes via the view
     * (that's where {@code formatCard} lives). Single-line errors via
     * {@code info.onError}.
     */
    private void handleShowCommand(String what) {
        String key = what.toLowerCase(Locale.ROOT);
        switch (key) {
            case "upper" -> printRow("Upper",
                    gameModel.getUpperDisplay(), gameModel.getUpperPickable());
            case "lower" -> printRow("Lower",
                    gameModel.getLowerDisplay(), gameModel.getLowerPickable());
            case "tile", "tiles" -> printTiles(gameModel.getAvailableOfferTiles());
            case "me" -> printMe();
            case "leaderboard", "ranking" -> printLeaderboard();
            default -> printOtherPlayer(key, what);
        }
    }

    private void printMe() {
        info.onInfo("=== Your stats ===");
        info.onInfo("nickname: " + gameModel.getNickname());
        info.onInfo("color:    "
                + (gameModel.getAssignedColor() == null ? "(not chosen)" : gameModel.getAssignedColor()));
        info.onInfo("food:     " + gameModel.getFood());
        info.onInfo("prestige: " + gameModel.getPrestige());
        PlayerState mine = gameModel.getPlayerState(gameModel.getNickname());
        List<CardView> myCards = mine == null ? List.of() : mine.getCollectedCards();
        if (myCards.isEmpty()) {
            info.onInfo("collected cards: (none yet)");
        } else {
            info.onInfo("collected cards:");
            int i = 1;
            for (CardView c : myCards) {
                info.onInfo("  " + i++ + ". " + c.prettyFormat());
            }
        }
    }

    /**
     * Renders the cached all-time leaderboard for the current
     * {@code playerCount} bucket. The cache lives in
     * {@link ClientMatchModel#getLeaderboard()}; it is filled by the
     * {@code LEADERBOARD_RESULT} broadcast that arrives at end of game
     * and cleared by {@code resetForLobby} when the player leaves the
     * room — so this command is meaningful between game-end and the
     * "leave" command, but is offered as an explicit lookup rather
     * than relying on the one-shot render of the end-of-game screen.
     * <p>If the cache is empty (server running without DB persistence,
     * or no game has finished yet in this session) the method emits a
     * single info line explaining why nothing is available.
     */
    private void printLeaderboard() {
        List<LeaderboardEntryView> entries = gameModel.getLeaderboard();
        if (entries.isEmpty()) {
            info.onInfo("No leaderboard available yet — finish a game first "
                    + "(or the server is running without database persistence).");
            return;
        }
        int myPos = gameModel.getMyLeaderboardPosition();
        int total = entries.size();
        int playerCount = gameModel.getLeaderboardPlayerCount();
        if (myPos > 0) {
            info.onInfo("Your position: #" + myPos + " of " + total
                    + " in " + playerCount + "-player games.");
        }
        info.onInfo("All-time leaderboard (" + playerCount + "-player games):");
        info.onInfo(String.format("  %-4s %-20s %5s  %4s  %s",
                "Rank", "Nickname", "PP", "Food", "Date"));
        for (LeaderboardEntryView e : entries) {
            info.onInfo(String.format("  #%-3d %-20s %5d  %4d  %s",
                    e.rank(), e.nickname(), e.prestige(), e.food(), e.gameDate()));
        }
    }

    private void printOtherPlayer(String key, String original) {
        String targetNick = key;
        for (TurnOrderEntryView entry : gameModel.getTurnOrder()) {
            if (entry.nickname().equalsIgnoreCase(key)) {
                targetNick = entry.nickname();
                break;
            }
        }
        PlayerState ps = gameModel.getPlayerState(targetNick);
        if (ps == null) {
            info.onError("Usage: show <upper|lower|tiles|me|leaderboard|<nickname>>. "
                    + "Unknown player or option: " + original);
            return;
        }
        info.onInfo("=== Stats for " + ps.getNickname() + " ===");
        info.onInfo("color:    "
                + (ps.getColor() == null ? "(not chosen)" : ps.getColor()));
        info.onInfo("food:     " + ps.getFood());
        info.onInfo("prestige: " + ps.getPrestige());
        List<CardView> theirs = ps.getCollectedCards();
        if (theirs.isEmpty()) {
            info.onInfo("collected cards: (none yet)");
        } else {
            info.onInfo("collected cards:");
            int i = 1;
            for (CardView c : theirs) {
                info.onInfo("  " + i++ + ". " + c.prettyFormat());
            }
        }
    }

    private void printRow(String label, List<CardView> displayed, List<CardView> pickable) {
        if (displayed.isEmpty()) {
            info.onInfo(label + " row: empty.");
            return;
        }
        info.onInfo(label + " row:");
        Map<String, Integer> remaining = new HashMap<>();
        for (CardView c : pickable) {
            String key = c == null ? "" : c.name() + "|" + c.kind();
            remaining.merge(key, 1, Integer::sum);
        }
        int i = 1;
        for (CardView card : displayed) {
            String key = card == null ? "" : card.name() + "|" + card.kind();
            boolean isPickable = remaining.getOrDefault(key, 0) > 0;
            if (isPickable) remaining.merge(key, -1, Integer::sum);
            String marker = isPickable ? "" : "  [not pickable]";
            info.onInfo("  " + i++ + ". " + CliClientView.formatCard(card) + marker);
        }
        if (!pickable.isEmpty()) {
            info.onInfo("To pick: \"pick " + label.toLowerCase(Locale.ROOT) + " <position>\".");
        }
    }

    private void printTiles(List<OfferTileView> tiles) {
        if (tiles.isEmpty()) {
            info.onInfo("No offer tiles available right now (not your turn to place).");
            return;
        }
        info.onInfo("Offer track tiles:");
        for (OfferTileView t : tiles.stream()
                .sorted(Comparator.comparingInt(OfferTileView::letterOrder))
                .toList()) {
            String label = t.letterLabel() == null ? String.valueOf(t.letterOrder()) : t.letterLabel();
            String status = t.free()
                    ? "free"
                    : "occupied by " + (t.occupiedByColor() == null ? "?" : t.occupiedByColor());
            info.onInfo(String.format(
                    "  [%d] %s — %s | action: %s",
                    t.letterOrder(), label, status,
                    CliClientView.formatOfferTileAction(t)));
        }
        info.onInfo("To place: \"place <letterOrder>\" with a free tile's number.");
    }

    // ── Allow-list ─────────────────────────────────────────────────────────

    /**
     * Set of commands the user is currently allowed to type. Driven by
     * lobby state + interaction state. CLI uses this to pre-filter
     * invalid input before the controller would.
     */
    public Set<String> allowedCommands() {
        if (lobbyModel.getCurrentRoom() == null) {
            return Set.of("create", "join", "refresh");
        }
        if (!lobbyModel.isCurrentRoomInGame()) {
            Set<String> base = new HashSet<>(Arrays.asList("leave", "ready", "refresh"));
            if (lobbyModel.canCurrentHostStartRoom()) base.add("start");
            return base;
        }
        Set<String> stateAllowed = switch (gameModel.getInteractionState()) {
            case CHOOSING_COLOR -> Set.of("color");
            case PLACE_TOTEM -> Set.of("place");
            case TURN_ACTION -> Set.of("pick", "end");
            case EXTRA_TURN_ACTION -> Set.of("extra-pick", "skip");
            case WAITING, GAME_ENDED -> Set.of();
            case SUSPENDED -> Set.of("leave");
        };
        Set<String> all = new HashSet<>(stateAllowed);
        all.add("show");
        all.add("me");
        return all;
    }

    private static boolean isGloballyAllowed(String command) {
        return "help".equals(command) || "quit".equals(command) || "exit".equals(command);
    }

    // ── Parsing helpers ────────────────────────────────────────────────────

    private static void requireLength(String[] parts, int required, String usage) {
        if (parts.length < required) throw new IllegalArgumentException(usage);
    }

    private static int parseInt(String raw, String errorMessage) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(errorMessage);
        }
    }

    private static int parseTargetPlayers(String raw) {
        int min = ConfigLoader.getInt("room.players.min", 2);
        int max = ConfigLoader.getInt("room.players.max", 5);
        int n = parseInt(raw, "targetPlayers must be an integer.");
        if (n < min || n > max) {
            throw new IllegalArgumentException("targetPlayers must be in [" + min + ", " + max + "].");
        }
        return n;
    }

    private static boolean parseRow(String raw) {
        String n = raw.toLowerCase(Locale.ROOT);
        return switch (n) {
            case "upper", "up", "u" -> true;
            case "lower", "low", "l" -> false;
            default -> throw new IllegalArgumentException("Row must be upper or lower.");
        };
    }

    /**
     * "ready"           → toggle current state
     * "ready on/true"   → ready
     * "ready off/false" → not ready
     */
    private static boolean parseReadyFlag(String[] parts, boolean current) {
        if (parts.length < 2) return !current;
        return switch (parts[1].toLowerCase(Locale.ROOT)) {
            case "on", "true", "yes" -> true;
            case "off", "false", "no" -> false;
            default -> throw new IllegalArgumentException(
                    "Usage: ready [on|off]  (no argument toggles)");
        };
    }

    private static boolean isColorName(String token) {
        if (token == null) return false;
        try {
            Color.valueOf(token.toUpperCase(Locale.ROOT));
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
