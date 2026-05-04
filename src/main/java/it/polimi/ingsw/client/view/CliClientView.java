package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
    }

    @Override
    public void renderGame(ClientMatchModel gameModel) {
        out.println();
        out.println("=== GAME ===");
        out.println("Resources: food=" + gameModel.getFood() + ", prestige=" + gameModel.getPrestige());
        if (gameModel.getAssignedColor() != null) {
            out.println("Your color: " + gameModel.getAssignedColor());
        }
        out.println("State: " + gameModel.getInteractionState().name());
        if (!gameModel.getUpperPickable().isEmpty()) {
            out.println("Upper row pickable: " + String.join(", ", gameModel.getUpperPickable()));
        }
        if (!gameModel.getLowerPickable().isEmpty()) {
            out.println("Lower row pickable: " + String.join(", ", gameModel.getLowerPickable()));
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

    @Override
    public void showError(String message) {
        out.println("[ERROR] " + message);
    }

    @Override
    public void showInfo(String message) {
        out.println("[INFO] " + message);
    }

    public String readLine(String prompt) {
        out.print(prompt);
        return scanner.nextLine().trim();
    }

    public int readInt(String prompt, int minInclusive, int maxInclusive) {
        while (true) {
            String raw = readLine(prompt);
            try {
                int parsed = Integer.parseInt(raw);
                if (parsed < minInclusive || parsed > maxInclusive) {
                    showError("Value must be between " + minInclusive + " and " + maxInclusive + ".");
                    continue;
                }
                return parsed;
            } catch (NumberFormatException ex) {
                showError("Please enter a valid integer.");
            }
        }
    }

    private List<String> lobbyCommands(ClientLobbyModel lobbyModel) {
        if (lobbyModel.getCurrentRoom() == null) {
            return Arrays.asList("create <2-5>", "join <roomId>", "refresh");
        }
        if (lobbyModel.isCurrentRoomInGame()) {
            return List.of("wait");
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
        return switch (gameModel.getInteractionState()) {
            case CHOOSING_COLOR -> List.of("color <RED|BLUE|BLACK|YELLOW|WHITE>");
            case PLACE_TOTEM -> List.of("place <tileIndex>");
            case TURN_ACTION -> List.of("pick <cardName> <upper|lower>", "end");
            case EXTRA_TURN_ACTION -> List.of("extra-pick <cardName>", "skip");
            case GAME_ENDED, WAITING -> List.of("wait");
        };
    }
}
