package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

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
 * Basic CLI implementation of {@link ClientView}.
 */
public class CliClientView implements ClientView {

    private final Scanner scanner;
    private final PrintStream out;

    public CliClientView() {
        this(System.in, System.out);
    }

    public CliClientView(InputStream inputStream, PrintStream out) {
        this.scanner = new Scanner(Objects.requireNonNull(inputStream));
        this.out = Objects.requireNonNull(out);
    }

    // ── Lobby ──────────────────────────────────────────────────────────────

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
     * Renders are debounced: every server event mutates the model and fires
     * a re-render, but events arrive in bursts of 2-4 within a few ms (e.g.
     * TOTEM_PLACED → OFFER_TILES_AVAILABLE → PLACE_YOUR_TOTEM). Without
     * debounce the player sees an intermediate WAITING render immediately
     * replaced by the final state — visual noise. Coalescing all fires
     * within the window into one render keeps the screen stable.
     */
    private static final long RENDER_DEBOUNCE_MS = 80;
    private final ScheduledExecutorService renderScheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "cli-render");
                t.setDaemon(true);
                return t;
            });
    private ScheduledFuture<?> pendingRender;

    @Override
    public synchronized void renderGame(ClientMatchModel gameModel) {
        lastModelForFlush = gameModel;
        if (pendingRender != null) {
            pendingRender.cancel(false);
        }
        pendingRender = renderScheduler.schedule(
                () -> doRenderGame(gameModel),
                RENDER_DEBOUNCE_MS, TimeUnit.MILLISECONDS);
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
     * Test hook: forces any pending debounced render to run immediately on
     * the calling thread. Useful in unit tests that assert on the output
     * stream right after calling {@link #renderGame} — the production
     * debounce window of {@value #RENDER_DEBOUNCE_MS}ms would otherwise
     * make the assertion race the scheduler. No-op if no render is
     * pending. Safe to call from any thread.
     */
    public synchronized void flushPendingRender() {
        if (pendingRender == null) return;
        ScheduledFuture<?> task = pendingRender;
        pendingRender = null;
        task.cancel(false);
        if (lastModelForFlush != null) {
            doRenderGame(lastModelForFlush);
        }
    }

    /**
     * Cached so {@link #flushPendingRender()} can render synchronously
     * without needing the caller to re-supply the model.
     */
    private ClientMatchModel lastModelForFlush;

    /**
     * Builds the default game render. Kept intentionally lean: only the
     * persistent context the player needs at-a-glance (resources, state,
     * turn order, offer tiles) plus the action commands. The board rows
     * (upper/lower), per-player details and personal collected cards are
     * available on demand via {@code show upper|lower|me|<nickname>} —
     * not printed here to avoid drowning the screen on every event.
     */
    private void appendGameRender(StringBuilder sb, ClientMatchModel gameModel) {
        // No active game → no game render. The exact "no game" fingerprint
        // is the shape resetForLobby() leaves the model in: every collection
        // empty AND interactionState back at WAITING. If even one of these
        // carries data, there is something to render — covers (a) tests
        // that exercise individual render branches by setting only one
        // field at a time, and (b) intermediate states between events
        // where, say, GAME_STARTED has populated turn order but the first
        // turn hasn't begun yet.
        //
        // Why the guard exists: the listener registered on the gameModel
        // fires synchronously on every fireChanged(), and resetForLobby()
        // calls fireChanged() at the end. Without this guard the player
        // who just typed `leave` would see a spurious "=== GAME ===" banner
        // with food=0, prestige=0, State=WAITING — confusing because they
        // are in the lobby, no longer in any game.
        if (isLobbyShape(gameModel)) return;

        sb.append('\n');
        sb.append("=== GAME ===\n");
        appendSuspendedBannerIfAny(sb, gameModel);
        appendResourcesAndState(sb, gameModel);
        appendWaitingFor(sb, gameModel);
        appendDisconnectedPlayers(sb, gameModel);
        appendTurnOrder(sb, gameModel);
        appendOfferTiles(sb, gameModel);
        appendFinalScores(sb, gameModel);
        appendLeaderboard(sb, gameModel);

        sb.append("Allowed commands: ").append(String.join(", ", gameCommands(gameModel))).append('\n');
        sb.append("Global commands: help, quit\n");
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
            sb.append("\n*** MATCH SUSPENDED ***\n");
            sb.append("Waiting for players to reconnect...\n");
        }
    }

    private static void appendResourcesAndState(StringBuilder sb, ClientMatchModel gameModel) {
        sb.append("Resources: food=").append(gameModel.getFood())
                .append(", prestige=").append(gameModel.getPrestige()).append('\n');
        if (gameModel.getAssignedColor() != null) {
            sb.append("Your color: ").append(gameModel.getAssignedColor()).append('\n');
        }
        sb.append("State: ").append(gameModel.getInteractionState().name()).append('\n');
    }

    /**
     * When I'm in WAITING and the server has told us whose turn it is,
     * surface the active player's nickname so the screen doesn't just
     * say "WAITING" with no context.
     */
    private static void appendWaitingFor(StringBuilder sb, ClientMatchModel gameModel) {
        String currentActor = gameModel.getCurrentActor();
        String myNickname = gameModel.getNickname();
        if (gameModel.getInteractionState() == ClientMatchModel.InteractionState.WAITING
                && currentActor != null
                && !currentActor.equals(myNickname)) {
            sb.append("Waiting for: ").append(currentActor).append("'s turn\n");
        }
    }

    private static void appendDisconnectedPlayers(StringBuilder sb, ClientMatchModel gameModel) {
        Set<String> disconnected = gameModel.getDisconnectedPlayers();
        if (!disconnected.isEmpty()) {
            sb.append("Disconnected: ").append(String.join(", ", disconnected)).append('\n');
        }
    }

    /** Always visible — cheap and the player wants to see whose turn it is at all times. */
    private void appendTurnOrder(StringBuilder sb, ClientMatchModel gameModel) {
        if (gameModel.getTurnOrder().isEmpty()) return;
        sb.append("Turn order:\n");
        String myNickname = gameModel.getNickname();
        int playerCount = gameModel.getTurnOrder().size();
        for (TurnOrderEntryView entry : gameModel.getTurnOrder()) {
            String marker = entry.nickname().equals(myNickname) ? " ← you" : "";
            sb.append(String.format("  %d. %-20s [%s]  food=%d | slot effect: %s%s%n",
                    entry.position(), entry.nickname(), entry.color(),
                    entry.food(),
                    formatTurnOrderSlotEffect(playerCount, entry.position()),
                    marker));
        }
    }

    /**
     * Offer track tiles, always visible when present (small footprint and
     * the player needs them to plan placements). Sorted by letter order.
     */
    private void appendOfferTiles(StringBuilder sb, ClientMatchModel gameModel) {
        if (gameModel.getAvailableOfferTiles().isEmpty()) return;
        sb.append("Offer track tiles:\n");
        boolean forPlacement =
                gameModel.getInteractionState() == ClientMatchModel.InteractionState.PLACE_TOTEM;
        for (OfferTileView t : gameModel.getAvailableOfferTiles().stream()
                .sorted(Comparator.comparingInt(OfferTileView::letterOrder))
                .toList()) {
            String label = t.letterLabel() == null ? String.valueOf(t.letterOrder()) : t.letterLabel();
            String status = t.free()
                    ? "free"
                    : "occupied by " + (t.occupiedByColor() == null ? "?" : t.occupiedByColor());
            sb.append(String.format("  [%d] %s — %s | action: %s%n",
                    t.letterOrder(), label, status, formatOfferTileAction(t)));
        }
        if (forPlacement) {
            sb.append("Type \"place <letterOrder>\" with a free tile's number "
                    + "(or \"show tiles\" to refresh this list).\n");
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
        out.println("[ERROR] " + message);
    }

    @Override
    public void onInfo(String message) {
        out.println("[INFO] " + message);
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
            case CHOOSING_COLOR -> List.of("color <RED|BLUE|BLACK|YELLOW|WHITE>");
            case PLACE_TOTEM -> List.of("place <letterOrder>");
            case TURN_ACTION -> List.of("pick <upper|lower> <position>", "end");
            case EXTRA_TURN_ACTION -> List.of("extra-pick <upper|lower> <position>", "skip");
            case GAME_ENDED, WAITING, SUSPENDED -> List.of();
        };
        List<String> all = new ArrayList<>(stateCommands);
        all.add("show <upper|lower|tiles|me|<nickname>>");
        all.add("me  (alias for: show me)");
        return all;
    }
}