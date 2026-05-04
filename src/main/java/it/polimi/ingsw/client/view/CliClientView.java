package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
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
        out.println("Resources: food=" + gameModel.getFood() + ", prestige=" + gameModel.getPrestige());
        if (gameModel.getAssignedColor() != null) {
            out.println("Your color: " + gameModel.getAssignedColor());
        }
        out.println("State: " + gameModel.getInteractionState().name());

        if (!gameModel.getTurnOrder().isEmpty()) {
            out.println("Turn order:");
            String myNickname = gameModel.getNickname();
            for (TurnOrderEntryView entry : gameModel.getTurnOrder()) {
                String marker = entry.nickname().equals(myNickname) ? " ← you" : "";
                out.printf("  %d. %-20s [%s]  food=%d%s%n",
                        entry.position(), entry.nickname(), entry.color(),
                        entry.food(), marker);
            }
        }

        renderRow("Upper row", gameModel.getUpperPickable());
        renderRow("Lower row", gameModel.getLowerPickable());

        if (!gameModel.getAvailableOfferTiles().isEmpty()
                && gameModel.getInteractionState() == ClientMatchModel.InteractionState.PLACE_TOTEM) {
            renderTiles(gameModel.getAvailableOfferTiles());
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
     * Renders a row of pickable cards as a numbered list. Position is
     * 1-based — that's the index the player passes to
     * {@code pick upper N} / {@code pick lower N}.
     */
    private void renderRow(String label, List<CardView> cards) {
        if (cards.isEmpty()) return;
        out.println(label + ":");
        int i = 1;
        for (CardView card : cards) {
            out.printf("  %d. %s%n", i++, formatCard(card));
        }
    }

    /**
     * One-line description of a card. Format example:
     * {@code HUNTER (CHARACTER, era I, meal=true, playersNumber=4)}
     */
    public static String formatCard(CardView card) {
        if (card == null) return "?";
        StringBuilder sb = new StringBuilder();
        sb.append(card.name());
        sb.append(" (").append(card.kind());
        if (card.era() != null) sb.append(", era ").append(card.era());
        if (card.food() != null) sb.append(", food=").append(card.food());
        if (card.prestige() != null) sb.append(", PP=").append(card.prestige());
        if (card.extras() != null) {
            for (Map.Entry<String, String> e : card.extras().entrySet()) {
                sb.append(", ").append(e.getKey()).append("=").append(e.getValue());
            }
        }
        sb.append(")");
        return sb.toString();
    }

    /**
     * Pretty-print of the available offer tiles: index, free/occupied,
     * picks, food bonus.
     */
    private void renderTiles(List<OfferTileView> tiles) {
        out.println("Available tiles for placement:");
        for (OfferTileView t : tiles) {
            String label = t.letterLabel() == null ? String.valueOf(t.letterOrder()) : t.letterLabel();
            String status = t.free()
                    ? "free"
                    : "occupied by " + (t.occupiedByColor() == null ? "?" : t.occupiedByColor());
            out.printf("  [%d] %s — %s | picks: upper=%d, lower=%d | food bonus=%d%n",
                    t.letterOrder(), label, status,
                    t.picksFromUpper(), t.picksFromLower(), t.foodAction());
        }
        out.println("Type \"place <letterOrder>\" with a free tile's number "
                + "(or \"show tiles\" to refresh this list).");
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
            case GAME_ENDED, WAITING -> List.of();
        };
        List<String> all = new ArrayList<>(stateCommands);
        all.add("show <upper|lower|tiles|me|<nickname>>");
        all.add("me  (alias for: show me)");
        return all;
    }
}
