package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.client.view.cli.Printer;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.match.view.*;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Basic CLI implementation of {@link ClientView}: prints a text snapshot of
 * the lobby/room ({@link #renderLobby}) or match
 * ({@link #renderGame}/{@link #appendGameRender}) state, and lists the
 * commands legal in the current state. Styling/colour comes from
 * {@link Printer}; commands are parsed by
 * {@code it.polimi.ingsw.client.view.cli.CliCommandRouter}.
 */
public class CliClientView implements ClientView {

    private final Scanner scanner;
    private final PrintStream out;
    private final long renderIdleMs;

    /** Convenience constructor wiring stdin/stdout. */
    public CliClientView() {
        this(System.in, System.out);
    }

    /** Reads the render-debounce window from {@code cli.render.idle.ms} (default 80ms); see {@link #renderGame}. */
    public CliClientView(InputStream inputStream, PrintStream out) {
        this(inputStream, out, ConfigLoader.getLong("cli.render.idle.ms", 80));
    }

    /**
     * @param inputStream  source for {@link #readLine}
     * @param out          destination for all rendered output
     * @param renderIdleMs debounce window for {@link #renderGame}; {@code <= 0} renders synchronously (no debounce)
     */
    public CliClientView(InputStream inputStream, PrintStream out, long renderIdleMs) {
        this.scanner = new Scanner(Objects.requireNonNull(inputStream));
        this.out = Objects.requireNonNull(out);
        this.renderIdleMs = renderIdleMs;
    }

    // ── Lobby ──────────────────────────────────────────────────────────────

    /**
     * {@link ClientView} callback: prints the lobby/room state — either the
     * list of open rooms ({@link ClientLobbyModel#getOpenRooms()}) if not in
     * a room, or the current room's summary and player list — followed by
     * the commands legal in this state ({@link #lobbyCommands}) and a
     * context-sensitive hint ({@link #nextStepHint}).
     *
     * @param lobbyModel the lobby model to render
     */
    @Override
    public void renderLobby(ClientLobbyModel lobbyModel) {
        out.println();
        out.println("=== LOBBY ===");
        RoomSummaryView current = lobbyModel.getCurrentRoomSummary();

        if (current == null) {
            out.println("You are not in a room.");
            List<RoomSummaryView> rooms = lobbyModel.getOpenRooms();
            if (rooms.isEmpty()) {
                out.println("Open rooms: none.");
            } else {
                out.println("Open rooms:");
                for (RoomSummaryView room : rooms) {
                    out.println(" - " + room.roomId().value()
                            + " | " + room.connectedPlayers() + "/" + room.targetPlayers()
                            + " | host: " + room.ownerNickname()
                            + " | state: " + room.state());
                }
            }
        } else {
            out.println("Current room: " + current.roomId().value()
                    + " | " + current.connectedPlayers() + "/" + current.targetPlayers()
                    + " | host: " + current.ownerNickname()
                    + " | state: " + current.state());
            if (current.players() != null && !current.players().isEmpty()) {
                out.println("Players: " + current.players().stream()
                        .map(player -> player.nickname()
                                + (player.host() ? " [host]" : "")
                                + (player.ready() ? " [ready]" : ""))
                        .collect(Collectors.joining(", ")));
            }
        }

        out.println("Allowed commands: " + String.join(", ", lobbyCommands(lobbyModel)));
        out.println("Global commands: help, quit");
        String hint = nextStepHint(lobbyModel);
        if (hint != null) {
            out.println("Next step: " + hint);
        }
    }

    private String nextStepHint(ClientLobbyModel lobbyModel) {
        RoomSummaryView current = lobbyModel.getCurrentRoomSummary();
        String me = lobbyModel.getNickname();

        if (current == null) {
            if (lobbyModel.getOpenRooms().isEmpty()) {
                return "no rooms yet — type \"create <2-5>\" to start one.";
            }
            return "type \"join <roomId>\" to join one of the rooms above, "
                    + "or \"create <2-5>\" to start a new one.";
        }

        if (current.state() == RoomState.IN_GAME) {
            return null;
        }

        boolean iAmHost = current.ownerNickname() != null
                && current.ownerNickname().equals(me);
        boolean iAmReady = current.players() != null
                && current.players().stream()
                .anyMatch(p -> p.nickname().equals(me) && p.ready());
        long readyCount = current.players() == null ? 0 :
                current.players().stream().filter(RoomPlayerView::ready).count();
        int connected = current.connectedPlayers();
        int target = current.targetPlayers();

        if (!iAmReady) {
            return "type \"ready\" to mark yourself ready"
                    + (connected < target ? " (waiting for more players to join)" : "")
                    + ".";
        }
        if (iAmHost) {
            if (lobbyModel.canCurrentHostStartRoom()) {
                return "everyone is ready — type \"start\" to begin the game.";
            }
            return "waiting for the other players to type \"ready\" "
                    + "(" + readyCount + "/" + connected + " ready, "
                    + connected + "/" + target + " connected).";
        }
        return "you are ready. Waiting for the host to start the game.";
    }

    // ── Game ───────────────────────────────────────────────────────────────

    /**
     * Last-printed snapshot. We only print when the rendered text actually
     * changed: every server event mutates the model and fires a re-render,
     * so without dedup the screen is spammed with identical sections (food
     * deltas, color-taken broadcasts, board updates etc. all fire one each).
     */
    private String lastGameSnapshot = "";

    /**
     * Renders wait for an idle window: every server event mutates the model
     * and fires a re-render, but events arrive in bursts of 2-4 within a
     * few ms (e.g. TOTEM_PLACED → OFFER_TILES_AVAILABLE → PLACE_YOUR_TOTEM).
     * Without this the player sees an intermediate WAITING render immediately
     * replaced by the final state — visual noise. Coalescing all fires
     * within the window into one render keeps the screen stable.
     */
    private final ScheduledExecutorService renderScheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "cli-render");
                t.setDaemon(true);
                return t;
            });
    private ScheduledFuture<?> pendingRender;

    @Override
    public synchronized void renderGame(ClientMatchModel gameModel) {
        if (pendingRender != null) {
            pendingRender.cancel(false);
        }
        if (renderIdleMs <= 0) {
            doRenderGame(gameModel);
            return;
        }
        pendingRender = renderScheduler.schedule(
                () -> doRenderGame(gameModel),
                renderIdleMs, TimeUnit.MILLISECONDS);
    }

    private synchronized void doRenderGame(ClientMatchModel gameModel) {
        StringBuilder sb = new StringBuilder();
        appendGameRender(sb, gameModel);
        String snapshot = sb.toString();
        if (snapshot.equals(lastGameSnapshot)) {
            return; // nothing visible changed since last render — skip the noise
        }
        lastGameSnapshot = snapshot;
        out.print(snapshot);
    }

    /**
     * Builds the default game render. Kept intentionally lean: only the
     * persistent context the player needs at-a-glance (resources, state,
     * turn order, offer tiles) plus the action commands. The board rows
     * (upper/lower), per-player details and personal collected cards are
     * available on demand via {@code show upper|lower|me|<nickname>} —
     * not printed here to avoid drowning the screen on every event.
     */
    private void appendGameRender(StringBuilder sb, ClientMatchModel gameModel) {
        // Guard: resetForLobby fires onChanged, don't render a stale game banner.
        if (isLobbyShape(gameModel)) return;

        sb.append('\n');
        sb.append(Printer.banner(Printer.BANNER_GAME)).append('\n');
        appendSuspendedBannerIfAny(sb, gameModel);
        appendEventResolutionBlock(sb, gameModel);
        appendDisconnectedPlayers(sb, gameModel);
        appendTurnOrder(sb, gameModel);
        appendOfferTiles(sb, gameModel);
        appendFinalScores(sb, gameModel);
        appendLeaderboard(sb, gameModel);
        appendInstruction(sb, gameModel);



        // For final position in a game
        if (gameModel.getInteractionState() == ClientMatchModel.InteractionState.GAME_ENDED && !gameModel.getFinalScores().isEmpty()) {

            EndGameScoreView winner = gameModel.getFinalScores()
                    .stream()
                    .max(
                            Comparator.comparingInt(EndGameScoreView::prestige)
                                    .thenComparingInt(EndGameScoreView::food)
                    )
                    .orElseThrow();

            sb.append (Printer.banner("\n     WINNER: "))
                    .append(Printer.emph(winner.nickname()))
                    .append( " with  ")
                    .append(Printer.value(winner.prestige()))
                    .append(" PP ; ")
                    .append(Printer.value(winner.food()))
                    .append(" FOOD . \n");

        }



        appendPlayerFooter(sb, gameModel);

        sb.append(Printer.label("Commands: ")).append(String.join(", ", gameCommands(gameModel))).append('\n');
        sb.append(Printer.label("Global: ")).append("help, quit\n");
    }

    private static void appendEventResolutionBlock(StringBuilder sb, ClientMatchModel gameModel) {
        List<ClientMatchModel.EventBlock> blocks = gameModel.getEventOverlayBlocks();
        boolean awaitingAck = gameModel.getInteractionState()
                == ClientMatchModel.InteractionState.WAITING_NEXT_ROUND_ACK;
        if (blocks.isEmpty() && !awaitingAck) return;

        String border = "=".repeat(60);
        sb.append(Printer.label(border)).append('\n');
        sb.append(Printer.banner("  ROUND " + gameModel.getCurrentRound()
                + " RESULTS  ·  ERA " + gameModel.getCurrentEraName())).append('\n');
        sb.append(Printer.label(border)).append('\n');

        if (blocks.isEmpty()) {
            sb.append("  ").append(Printer.emph("Round events resolved without effects.")).append('\n');
        } else {
            for (int i = 0; i < blocks.size(); i++) {
                if (i > 0) sb.append(Printer.label("  ---")).append('\n');
                ClientMatchModel.EventBlock b = blocks.get(i);
                sb.append("  ").append(Printer.emph("Event resolved: " + b.title())).append('\n');
                for (String line : b.lines()) {
                    sb.append("    ").append(colorizeEffectLine(line)).append('\n');
                }
            }
        }

        sb.append(Printer.label(border)).append('\n');
        if (gameModel.getInteractionState()
                == ClientMatchModel.InteractionState.WAITING_NEXT_ROUND_ACK) {
            if (!gameModel.isMyAckSent()) {
                sb.append("  ").append(Printer.hint(
                        "When you're done reviewing, type 'next' to continue.")).append('\n');
            } else if (!gameModel.getPendingNextRoundAcks().isEmpty()) {
                sb.append("  ").append(Printer.waitingTurn(
                        "Waiting for: " + String.join(", ", gameModel.getPendingNextRoundAcks())))
                        .append('\n');
            }
            sb.append(Printer.label(border)).append('\n');
        }
    }

    private static String colorizeEffectLine(String raw) {
        int arrow = raw.indexOf('→');
        if (arrow < 0) return raw;
        String nick = raw.substring(0, arrow).trim();
        String rest = raw.substring(arrow + 1).trim();
        StringBuilder out = new StringBuilder();
        out.append(Printer.emph(nick)).append("  ->  ");
        for (String part : rest.split(",")) {
            String p = part.trim();
            if (out.charAt(out.length() - 1) != ' ') out.append(", ");
            out.append(colorizeEffectToken(p));
        }
        return out.toString();
    }

    private static String colorizeEffectToken(String token) {
        int spc = token.indexOf(' ');
        if (spc < 0) return token;
        String num = token.substring(0, spc);
        String unit = token.substring(spc + 1);
        if (num.length() < 2 || (num.charAt(0) != '+' && num.charAt(0) != '-')) return token;
        try {
            int n = Integer.parseInt(num.substring(1));
            String sign = String.valueOf(num.charAt(0));
            return sign + Printer.value(n) + " " + unit;
        } catch (NumberFormatException ex) {
            return token;
        }
    }

    /** "Lobby shape": every game-side collection empty and state at WAITING. */
    private static boolean isLobbyShape(ClientMatchModel gameModel) {
        return gameModel.getTurnOrder().isEmpty()
                && gameModel.getUpperPickable().isEmpty()
                && gameModel.getLowerPickable().isEmpty()
                && gameModel.getAvailableOfferTiles().isEmpty()
                && gameModel.getFinalScores().isEmpty()
                && gameModel.getInteractionState() == ClientMatchModel.InteractionState.WAITING;
    }

    private static void appendSuspendedBannerIfAny(StringBuilder sb, ClientMatchModel gameModel) {
        if (gameModel.getInteractionState() == ClientMatchModel.InteractionState.SUSPENDED) {
            sb.append(Printer.error(Printer.BANNER_SUSPENDED)).append('\n');
            sb.append(Printer.waitingTurn("Waiting for players to reconnect...")).append('\n');
        }
    }

    /**
     * Footer at the bottom of every game render. Shows identity, color,
     * resources and collected-cards count. Reused by {@code show me}.
     */
    public static void appendPlayerFooter(StringBuilder sb, ClientMatchModel gameModel) {
        sb.append(Printer.separator(72)).append('\n');
        appendPlayerFooterRaw(sb, gameModel);
    }

    /** Bare footer line — no separator above. */
    public static void appendPlayerFooterRaw(StringBuilder sb, ClientMatchModel gameModel) {
        String me = gameModel.getNickname();
        PlayerState ps = gameModel.getPlayerState(me);
        int collected = (ps == null) ? 0 : ps.getCollectedCards().size();
        String colorTag = gameModel.getAssignedColor() == null
                ? ""
                : " [" + Printer.playerColor(gameModel.getAssignedColor()) + "]";
        sb.append("You — ").append(Printer.emph(me)).append(colorTag)
                .append("  " + Printer.SEP_BAR + "  food=").append(Printer.value(gameModel.getFood()))
                .append("  prestige=").append(Printer.value(gameModel.getPrestige()))
                .append("  " + Printer.SEP_BAR + "  cards: ").append(Printer.value(collected))
                .append('\n');
    }

    /**
     * Translates {@link ClientMatchModel.InteractionState} into a dynamic
     * English prompt. TURN_ACTION / EXTRA_TURN_ACTION read the
     * remaining-pick counters so the message updates after every pick.
     */
    private static void appendInstruction(StringBuilder sb, ClientMatchModel gameModel) {
        switch (gameModel.getInteractionState()) {
            case CHOOSING_COLOR -> {
                if (gameModel.getAssignedColor() != null) {
                    sb.append(Printer.waitingTurn(Printer.ICON_WAITING + " Waiting for other players to pick their colors…")).append('\n');
                    return;
                }
                List<String> available = new ArrayList<>();
                for (String c : Printer.PLAYER_COLOR_NAMES) {
                    if (!gameModel.getAssignedColors().contains(c)) available.add(Printer.playerColor(c));
                }
                sb.append(Printer.myTurn(Printer.ICON_PROMPT + " Pick your color.")).append(" Available: ")
                        .append(String.join(", ", available)).append('\n');
                sb.append("  ").append(Printer.hint("(hint: type 'color <name>', e.g. 'color RED')")).append('\n');
            }
            case PLACE_TOTEM -> {
                sb.append(Printer.myTurn(Printer.ICON_PROMPT + " Place your totem.")).append(" Pick a free tile from the offer track above.\n");
                sb.append("  ").append(Printer.hint("(hint: type 'place <letterOrder>', e.g. 'place 1')")).append('\n');
            }
            case TURN_ACTION -> {
                int up = gameModel.getRemainingUpperPicks();
                int lo = gameModel.getRemainingLowerPicks();
                if (up == 0 && lo == 0) {
                    sb.append(Printer.myTurn(Printer.ICON_PROMPT + " Your turn.")).append(" No picks left. ")
                            .append(Printer.waitingTurn("Type 'end' to pass the turn.")).append('\n');
                } else {
                    sb.append(Printer.myTurn(Printer.ICON_PROMPT + " Your turn.")).append(" You can still pick ")
                            .append(Printer.value(up)).append(" from upper, ")
                            .append(Printer.value(lo)).append(" from lower.\n");
                    sb.append("  Type 'pick <upper|lower> <pos>' to pick, or 'end' when done.\n");
                    sb.append("  ").append(Printer.hint("(hint: 'show upper' or 'show lower' lists the cards available right now)")).append('\n');
                }
            }
            case EXTRA_TURN_ACTION -> {
                int up = gameModel.getRemainingUpperPicks();
                sb.append(Printer.myTurn(Printer.ICON_PROMPT + " Extra turn.")).append(" You can pick ")
                        .append(Printer.value(up)).append(" from upper, or type 'skip'.\n");
                sb.append("  ").append(Printer.hint("(hint: 'show upper' lists the cards you can buy now)")).append('\n');
            }
            case WAITING -> {
                String currentActor = gameModel.getCurrentActor();
                if (currentActor != null && !currentActor.equals(gameModel.getNickname())) {
                    String color = colorOf(gameModel, currentActor);
                    String colorTag = (color == null) ? "" : " (" + Printer.playerColor(color) + ")";
                    sb.append(Printer.waitingTurn(Printer.ICON_WAITING + " Waiting for ")).append(Printer.emph(currentActor))
                            .append(colorTag).append(Printer.waitingTurn(" to play.")).append('\n');
                    sb.append("  ").append(Printer.hint("(hint: use 'show me' or 'show <nickname>' to inspect collections)")).append('\n');
                }
            }
            case WAITING_NEXT_ROUND_ACK -> {} // prompt already shown by appendEventResolutionBlock
            case SUSPENDED -> {} // banner already shown by appendSuspendedBannerIfAny
            case GAME_ENDED -> sb.append(Printer.banner(Printer.ICON_GAME_ENDED + " Game over."))
                    .append(" See final scores and leaderboard above.\n");
        }
    }

    /** Looks up a player's color via the turn order. */
    private static String colorOf(ClientMatchModel gameModel, String nickname) {
        for (TurnOrderEntryView entry : gameModel.getTurnOrder()) {
            if (entry.nickname().equals(nickname)) return entry.color();
        }
        return null;
    }

    private static void appendDisconnectedPlayers(StringBuilder sb, ClientMatchModel gameModel) {
        Set<String> disconnected = gameModel.getDisconnectedPlayers();
        if (!disconnected.isEmpty()) {
            sb.append(Printer.error("Disconnected: "))
                    .append(String.join(", ", disconnected)).append('\n');
        }
    }

    /** Always visible — cheap and the player wants to see whose turn it is at all times. */
    private void appendTurnOrder(StringBuilder sb, ClientMatchModel gameModel) {
        if (gameModel.getTurnOrder().isEmpty()) return;
        sb.append(Printer.label("Turn order:")).append('\n');
        String myNickname = gameModel.getNickname();
        String currentActor = gameModel.getCurrentActor();
        int playerCount = gameModel.getTurnOrder().size();
        for (TurnOrderEntryView entry : gameModel.getTurnOrder()) {
            boolean isMe = entry.nickname().equals(myNickname);
            boolean isCurrent = entry.nickname().equals(currentActor);
            String prefix = isCurrent ? Printer.myTurn(Printer.ICON_CURRENT) : "  ";
            String row = String.format("%d. %-20s [%s]  food=%d | slot: %s%s",
                    entry.position(), entry.nickname(),
                    Printer.playerColor(entry.color()),
                    entry.food(),
                    formatTurnOrderSlotEffect(playerCount, entry.position()),
                    isMe ? "  " + Printer.ICON_YOU_MARKER : "");
            sb.append(prefix).append(isCurrent ? Printer.myTurn(row) : row).append('\n');
        }
    }

    /**
     * Offer track tiles, always visible when present (small footprint and
     * the player needs them to plan placements). Sorted by letter order.
     */
    private void appendOfferTiles(StringBuilder sb, ClientMatchModel gameModel) {
        if (gameModel.getAvailableOfferTiles().isEmpty()) return;
        sb.append(Printer.label("Offer track tiles:")).append('\n');
        String myColor = gameModel.getAssignedColor();
        for (OfferTileView t : gameModel.getAvailableOfferTiles().stream()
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
            sb.append(String.format("  [%d] %s — %s | action: %s%n",
                    t.letterOrder(), label, status, formatOfferTileAction(t)));
        }
    }

    /** End-of-game block. One-shot — included as soon as scores arrive. */
    private static void appendFinalScores(StringBuilder sb, ClientMatchModel gameModel) {
        if (gameModel.getFinalScores().isEmpty()) return;
        sb.append("Final scores:\n");
        for (var s : gameModel.getFinalScores()) {
            sb.append(String.format("  %-20s %5d PP  %3d food%n",
                    s.nickname(), s.prestige(), s.food()));
        }
    }

    /** All-time leaderboard for this player count, with the local player's position highlighted. */
    private static void appendLeaderboard(StringBuilder sb, ClientMatchModel gameModel) {
        if (gameModel.getLeaderboard().isEmpty()) return;
        int myPos = gameModel.getMyLeaderboardPosition();
        int total = gameModel.getLeaderboard().size();
        int playerCount = gameModel.getLeaderboardPlayerCount();
        if (myPos > 0) {
            sb.append("Your position: #").append(myPos)
                    .append(" of ").append(total)
                    .append(" in ").append(playerCount)
                    .append("-player games.\n");
        }
        sb.append("All-time leaderboard (")
                .append(playerCount)
                .append("-player games):\n");
        sb.append(String.format("  %-4s %-20s %5s  %4s  %s%n",
                "Rank", "Nickname", "PP", "Food", "Date"));
        for (LeaderboardEntryView e : gameModel.getLeaderboard()) {
            sb.append(String.format("  #%-3d %-20s %5d  %4d  %s%n",
                    e.rank(), e.nickname(), e.prestige(), e.food(), e.gameDate()));
        }
    }

    /**
     * One-line description of a card, null-safe. Returns {@code "?"}
     * for {@code null}, otherwise delegates to
     * a CLI-oriented formatter that keeps key gameplay fields visible.
     */
    public static String formatCard(CardView card) {
        if (card == null) return "?";
        StringBuilder sb = new StringBuilder();
        sb.append(card.name() == null ? "?" : card.name());
        sb.append(" [").append(card.kind() == null ? "?" : card.kind());
        if (card.era() != null) sb.append(" | era=").append(card.era());
        if (card.food() != null) sb.append(" | food=").append(card.food());
        if (card.prestige() != null) sb.append(" | PP=").append(card.prestige());
        if (card.extras() != null && !card.extras().isEmpty()) {
            String extras = card.extras().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(e -> e.getKey() + "=" + e.getValue())
                    .collect(Collectors.joining(", "));
            sb.append(" | ").append(extras);
        }
        sb.append("]");
        return sb.toString();
    }

    public static String formatOfferTileAction(OfferTileView tile) {
        if (tile == null) return "?";
        List<String> parts = new ArrayList<>();
        if (tile.picksFromUpper() > 0 || tile.picksFromLower() > 0) {
            parts.add("pick upper=" + tile.picksFromUpper() + ", lower=" + tile.picksFromLower());
        }
        if (tile.foodAction() > 0) {
            parts.add("gain food=" + tile.foodAction());
        }
        if (parts.isEmpty()) {
            return "no card/food action";
        }
        return String.join(" + ", parts);
    }

    private static String formatTurnOrderSlotEffect(int playerCount, int oneBasedPosition) {
        return switch (playerCount) {
            case 2 -> switch (oneBasedPosition) {
                case 1 -> "+1 food";
                case 2 -> "last: pay 1 food or lose 2 PP";
                default -> "none";
            };
            case 3 -> switch (oneBasedPosition) {
                case 1 -> "+2 food";
                case 3 -> "last: pay 1 food or lose 2 PP";
                default -> "none";
            };
            case 4 -> switch (oneBasedPosition) {
                case 1 -> "+2 food";
                case 2 -> "+1 food";
                case 4 -> "last: pay 1 food or lose 2 PP";
                default -> "none";
            };
            case 5 -> switch (oneBasedPosition) {
                case 1 -> "+3 food";
                case 2 -> "+1 food";
                case 5 -> "last: pay 1 food or lose 2 PP";
                default -> "none";
            };
            default -> "none";
        };
    }

    @Override
    public void onError(String message) {
        out.println(Printer.error("[ERROR] " + message));
    }

    @Override
    public void onInfo(String message) {
        out.println(Printer.label("[INFO] ") + message);
    }

    public String readLine(String prompt) {
        out.print(prompt);
        return scanner.nextLine().trim();
    }

    // ── Command lists ──────────────────────────────────────────────────────

    private List<String> lobbyCommands(ClientLobbyModel lobbyModel) {
        if (lobbyModel.getCurrentRoom() == null) {
            return Arrays.asList("create <2-5>", "join <roomId>", "refresh");
        }
        if (lobbyModel.isCurrentRoomInGame()) {
            return List.of();
        }
        List<String> commands = new ArrayList<>();
        commands.add("leave");
        commands.add(lobbyModel.isCurrentUserReady() ? "ready off" : "ready on");
        commands.add("refresh");
        if (lobbyModel.isCurrentUserHost()) {
            commands.add("start");
        }
        return commands;
    }

    private List<String> gameCommands(ClientMatchModel gameModel) {
        // Stateful (action) commands depend on what the player is allowed to do.
        // Read-only ("show ...", "me") commands are always available.
        List<String> stateCommands = switch (gameModel.getInteractionState()) {
            case CHOOSING_COLOR -> colorCommandsFor(gameModel);
            case PLACE_TOTEM -> List.of("place <letterOrder>");
            case TURN_ACTION -> List.of("pick <upper|lower> <position>", "end");
            case EXTRA_TURN_ACTION -> List.of("extra-pick <upper|lower> <position>", "skip");
            case WAITING_NEXT_ROUND_ACK ->
                    gameModel.isMyAckSent() ? List.of() : List.of("next");
            case GAME_ENDED -> List.of("lobby");
            case WAITING, SUSPENDED -> List.of();
        };
        List<String> all = new ArrayList<>(stateCommands);
        all.add("show <upper|lower|tiles|me|<nickname>>");
        all.add("me(alias for: show me)");
        return all;
    }

    private static List<String> colorCommandsFor(ClientMatchModel gameModel) {
        if (gameModel.getAssignedColor() != null) {
            return List.of();
        }
        Set<String> taken = gameModel.getAssignedColors();
        List<String> available = new ArrayList<>();
        for (String c : Printer.PLAYER_COLOR_NAMES) {
            if (!taken.contains(c)) available.add(c);
        }
        if (available.isEmpty()) {
            return List.of();
        }
        return List.of("color <" + String.join("|", available) + ">");
    }
}