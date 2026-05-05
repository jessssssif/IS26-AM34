package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Scanner;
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
                current.players().stream().filter(it.polimi.ingsw.shared.lobby.RoomPlayerView::ready).count();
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

    @Override
    public void renderGame(ClientMatchModel gameModel) {
        out.println();
        out.println("=== GAME ===");
        if (gameModel.getInteractionState() == ClientMatchModel.InteractionState.SUSPENDED) {
            out.println("\n*** MATCH SUSPENDED ***");
            out.println("Waiting for players to reconnect...");
        }
        out.println("Resources: food=" + gameModel.getFood() + ", prestige=" + gameModel.getPrestige());
        if (gameModel.getAssignedColor() != null) {
            out.println("Your color: " + gameModel.getAssignedColor());
        }
        out.println("State: " + gameModel.getInteractionState().name());

        java.util.Set<String> disconnected = gameModel.getDisconnectedPlayers();
        if (!disconnected.isEmpty()) {
            out.println("Disconnected: " + String.join(", ", disconnected));
        }

        if (!gameModel.getTurnOrder().isEmpty()) {
            out.println("Turn order:");
            String myNickname = gameModel.getNickname();
            int playerCount = gameModel.getTurnOrder().size();
            for (TurnOrderEntryView entry : gameModel.getTurnOrder()) {
                String marker = entry.nickname().equals(myNickname) ? " ← you" : "";
                out.printf("  %d. %-20s [%s]  food=%d | slot effect: %s%s%n",
                        entry.position(), entry.nickname(), entry.color(),
                        entry.food(),
                        formatTurnOrderSlotEffect(playerCount, entry.position()),
                        marker);
            }
        }
        renderPlayersSnapshot(gameModel);

        // Render the full visible board (events and unaffordable
        // buildings included). Pick attempts will be validated
        // against the pickable subset by the controller, so we mark
        // non-pickable cards inline with a hint instead of hiding
        // them — this matches the physical game where every card on
        // the table is always visible.
        renderRowWithPickability("Upper row",
                gameModel.getUpperDisplay(), gameModel.getUpperPickable());
        renderRowWithPickability("Lower row",
                gameModel.getLowerDisplay(), gameModel.getLowerPickable());

        if (!gameModel.getAvailableOfferTiles().isEmpty()) {
            renderTiles(
                    gameModel.getAvailableOfferTiles(),
                    gameModel.getInteractionState() == ClientMatchModel.InteractionState.PLACE_TOTEM
            );
        }

        if (!gameModel.getFinalScores().isEmpty()) {
            out.println("Final scores:");
            gameModel.getFinalScores().forEach(s ->
                    out.printf("  %-20s %5d PP  %3d food%n", s.nickname(), s.prestige(), s.food()));
        }
        if (!gameModel.getLeaderboard().isEmpty()) {
            out.println("All-time leaderboard (" + gameModel.getLeaderboardPlayerCount() + "-player games):");
            out.printf("  %-4s %-20s %5s  %4s  %s%n", "Rank", "Nickname", "PP", "Food", "Date");
            for (LeaderboardEntryView e : gameModel.getLeaderboard()) {
                out.printf("  #%-3d %-20s %5d  %4d  %s%n",
                        e.rank(), e.nickname(), e.prestige(), e.food(), e.gameDate());
            }
        }
        out.println("Allowed commands: " + String.join(", ", gameCommands(gameModel)));
        out.println("Global commands: help, quit");
    }

    /**
     * Renders the full visible row, marking non-pickable cards with
     * a {@code (not pickable)} suffix. The position number is the
     * 1-based row index — the same number the player passes to
     * {@code pick upper N}. Pick attempts on a non-pickable position
     * (events always; unaffordable buildings; unavailable picks for
     * the current tile) are caught client-side by the controller and
     * shown as an error.
     */
    private void renderRowWithPickability(String label,
                                          List<CardView> displayed,
                                          List<CardView> pickable) {
        if (displayed.isEmpty()) return;
        // Build a multiset of pickable card names — using a count-map
        // so identical duplicates (e.g. two HUNTERs in the row) are
        // handled correctly: the first one we see is marked pickable
        // and we decrement; the second (if no duplicate in pickable)
        // is marked not pickable.
        Map<String, Integer> remaining = new java.util.HashMap<>();
        for (CardView c : pickable) {
            String key = c == null ? "" : c.name() + "|" + c.kind();
            remaining.merge(key, 1, Integer::sum);
        }
        out.println(label + " (" + displayed.size()
                + " cards, currently pickable: " + pickable.size() + "):");
        int i = 1;
        for (CardView card : displayed) {
            String key = card == null ? "" : card.name() + "|" + card.kind();
            boolean isPickable = remaining.getOrDefault(key, 0) > 0;
            if (isPickable) remaining.merge(key, -1, Integer::sum);
            String marker = isPickable ? "" : "  [not pickable]";
            out.printf("  %d. %s%s%n", i++, formatCard(card), marker);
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

    /**
     * Pretty-print of the available offer tiles: index, free/occupied,
     * picks, food bonus.
     */
    private void renderTiles(List<OfferTileView> tiles, boolean forPlacement) {
        out.println("Offer track tiles:");
        for (OfferTileView t : tiles.stream()
                .sorted(java.util.Comparator.comparingInt(OfferTileView::letterOrder))
                .toList()) {
            String label = t.letterLabel() == null ? String.valueOf(t.letterOrder()) : t.letterLabel();
            String status = t.free()
                    ? "free"
                    : "occupied by " + (t.occupiedByColor() == null ? "?" : t.occupiedByColor());
            out.printf("  [%d] %s — %s | action: %s%n",
                    t.letterOrder(), label, status,
                    formatOfferTileAction(t));
        }
        if (forPlacement) {
            out.println("Type \"place <letterOrder>\" with a free tile's number "
                    + "(or \"show tiles\" to refresh this list).");
        }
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

    private void renderPlayersSnapshot(ClientMatchModel gameModel) {
        if (gameModel.getTurnOrder().isEmpty()) return;
        out.println("Players snapshot:");
        String myNickname = gameModel.getNickname();
        for (TurnOrderEntryView entry : gameModel.getTurnOrder()) {
            PlayerState state = gameModel.getPlayerState(entry.nickname());
            String color = state != null && state.getColor() != null ? state.getColor() : entry.color();
            int food = state != null ? state.getFood() : entry.food();
            int prestige = state != null
                    ? state.getPrestige()
                    : (entry.nickname().equals(myNickname) ? gameModel.getPrestige() : 0);
            List<CardView> cards = state == null ? List.of() : state.getCollectedCards();
            String marker = entry.nickname().equals(myNickname) ? " (you)" : "";
            out.printf("  - %s%s | color=%s | food=%d | prestige=%d | cards=%d%n",
                    entry.nickname(), marker, color, food, prestige, cards.size());
            if (!cards.isEmpty()) {
                renderCollectedCardSummary(cards);
            }
        }
    }

    private void renderCollectedCardSummary(List<CardView> cards) {
        Map<String, Integer> characterCounts = new LinkedHashMap<>();
        Map<String, Integer> buildingCounts = new LinkedHashMap<>();
        for (CardView card : cards) {
            if (card == null || card.name() == null) continue;
            String kind = card.kind() == null ? "" : card.kind();
            if ("CHARACTER".equals(kind)) {
                characterCounts.merge(card.name(), 1, Integer::sum);
            } else if ("BUILDING".equals(kind)) {
                buildingCounts.merge(card.name(), 1, Integer::sum);
            }
        }
        if (!characterCounts.isEmpty()) {
            out.println("      characters: " + summarizeCounts(characterCounts));
        }
        if (!buildingCounts.isEmpty()) {
            out.println("      buildings:  " + summarizeCounts(buildingCounts));
        }
    }

    private static String summarizeCounts(Map<String, Integer> counts) {
        return counts.entrySet().stream()
                .map(e -> e.getKey() + " x" + e.getValue())
                .collect(Collectors.joining(", "));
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
        if (lobbyModel.canCurrentHostStartRoom()) {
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
