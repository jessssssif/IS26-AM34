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
 * CLI-only adapter from raw input strings to controller calls. Bridges
 * the textual interface and the UI-agnostic
 * {@link ClientLobbyController} / {@link ClientMatchController}. JavaFX
 * scenes bypass this class and call controllers directly.
 *
 * <p>The router does not render the model — Observer-driven view does.
 */
public class CliCommandRouter {

    private final InfoListener info;
    private final ClientView view;          // for inspect commands ("show ...") that print multi-line
    private final ClientLobbyModel lobbyModel;
    private final ClientMatchModel gameModel;
    private final ClientLobbyController lobbyController;

    /**
     * @param info            sink for single-line info/error messages
     * @param view            full-screen renderer used by "lobby"/"help" and
     *                         multi-line "show ..." output
     * @param lobbyModel      read-only lobby state, consulted to decide which
     *                         commands are currently allowed
     * @param gameModel       read-only match state, consulted by "show"/"me"/
     *                         "leaderboard" and the colour-shortcut rewrite
     * @param lobbyController dispatch target for lobby commands
     *                         (create/join/leave/ready/start/refresh)
     */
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

    /** Outcome of dispatching one command line. Exhaustive switch in the caller. */
    public enum Result { CONTINUE, SHUTDOWN, JOIN_ATTEMPT }

    /**
     * Dispatch a single command line. Returns a {@link Result} the
     * caller (typically {@code ClientMain.runCommandLoop}) acts on.
     *
     * @param line              raw user input
     * @param currentController the in-game controller, or {@code null}
     *                          when no game is in progress
     */
    public Result handle(String line, ClientMatchController currentController) {
        if (line == null || line.isBlank()) return Result.CONTINUE;
        String[] parts = line.trim().split("\\s+");

        // Contextual shortcut: bare colour name (e.g. "RED") during
        // CHOOSING_COLOR is rewritten to "color RED".
        if (lobbyModel.isCurrentRoomInGame()
                && gameModel.getInteractionState() == ClientMatchModel.InteractionState.CHOOSING_COLOR
                && gameModel.getAssignedColor() == null
                && parts.length == 1
                && isColorName(parts[0])) {
            parts = new String[]{"color", parts[0]};
        }

        String command = parts[0].toLowerCase(Locale.ROOT);

        if (!isGloballyAllowed(command)
                && !allowedCommands().contains(command)) {
            info.onError("Command not allowed right now. Allowed: "
                    + String.join(", ", allowedCommands()));
            return Result.CONTINUE;
        }

        try {
            return dispatch(command, parts, currentController);
        } catch (IllegalArgumentException ex) {
            info.onError(ex.getMessage());
            return Result.CONTINUE;
        }
    }

    private Result dispatch(String command, String[] parts, ClientMatchController gameController) {
        if ("quit".equals(command) || "exit".equals(command)) {
            return Result.SHUTDOWN;
        }
        if ("lobby".equals(command)) {
            view.renderLobby(lobbyModel);
            return Result.CONTINUE;
        }
        if ("help".equals(command)) {
            // Re-render whatever screen is current. The view pulls from
            // the model; nothing to push here.
            if (lobbyModel.isCurrentRoomInGame()) {
                view.renderGame(gameModel);
            } else {
                view.renderLobby(lobbyModel);
            }
            return Result.CONTINUE;
        }

        boolean isJoinAttempt = "create".equals(command) || "join".equals(command);

        if (lobbyModel.isCurrentRoomInGame()) {
            handleGameCommand(gameController, parts);
        } else {
            handleLobbyCommand(parts);
        }

        return isJoinAttempt ? Result.JOIN_ATTEMPT : Result.CONTINUE;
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
            case "next" -> {
                gameModel.markMyAckSent();
                gameController.sendNextRoundAck();
            }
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
        StringBuilder footer = new StringBuilder();
        CliClientView.appendPlayerFooterRaw(footer, gameModel);
        for (String line : footer.toString().split("\n")) {
            if (!line.isEmpty()) info.onInfo(line);
        }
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
     * Renders the cached leaderboard for the current playerCount.
     * Cache filled by LEADERBOARD_RESULT at end of game, cleared by
     * {@code resetForLobby}; empty cache = no DB, no completed games.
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
            String marker = isPickable
                    ? "  " + Printer.available("(pickable)")
                    : "  " + Printer.label("(not pickable)");
            info.onInfo("  " + i++ + ". " + CliClientView.formatCard(card) + marker);
        }
        if (!pickable.isEmpty()) {
            info.onInfo(Printer.hint("To pick: \"pick " + label.toLowerCase(Locale.ROOT) + " <position>\"."));
        }
    }

    private void printTiles(List<OfferTileView> tiles) {
        if (tiles.isEmpty()) {
            info.onInfo("No offer tiles available right now (not your turn to place).");
            return;
        }
        info.onInfo("Offer track tiles:");
        String myColor = gameModel.getAssignedColor();
        for (OfferTileView t : tiles.stream()
                .sorted(Comparator.comparingInt(OfferTileView::letterOrder))
                .toList()) {
            String label = t.letterLabel() == null ? String.valueOf(t.letterOrder()) : t.letterLabel();
            String status;
            if (t.free()) {
                status = Printer.available("free");
            } else if (t.occupiedByColor() == null) {
                status = "occupied by ?";
            } else if (t.occupiedByColor().equalsIgnoreCase(myColor)) {
                status = "occupied by you (" + Printer.playerColor(t.occupiedByColor()) + ")";
            } else {
                status = "occupied by " + Printer.playerColor(t.occupiedByColor());
            }
            info.onInfo(String.format(
                    "  [%d] %s — %s | action: %s",
                    t.letterOrder(), label, status,
                    CliClientView.formatOfferTileAction(t)));
        }
        info.onInfo(Printer.hint("To place: \"place <letterOrder>\" with a free tile's number."));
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
            case CHOOSING_COLOR -> gameModel.getAssignedColor() == null
                    ? Set.of("color")
                    : Set.of();
            case PLACE_TOTEM -> Set.of("place");
            case TURN_ACTION -> Set.of("pick", "end");
            case EXTRA_TURN_ACTION -> Set.of("extra-pick", "skip");
            case WAITING_NEXT_ROUND_ACK ->
                    gameModel.isMyAckSent() ? Set.of() : Set.of("next");
            case GAME_ENDED -> Set.of("lobby");
            case WAITING -> Set.of();
            case SUSPENDED -> Set.of("leave");
        };
        Set<String> all = new HashSet<>(stateAllowed);
        all.add("show");
        all.add("me");
        return all;
    }

    private static boolean isGloballyAllowed(String command) {
        return "help".equals(command) || "quit".equals(command)
                || "exit".equals(command) || "lobby".equals(command);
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
