package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientModel;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.Objects;
import java.util.Scanner;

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
        out.println("Available actions: create <players>, join <roomId>, leave <roomId>, ready <roomId>, start <roomId>, refresh");
    }

    @Override
    public void renderGame(ClientModel gameModel) {
        out.println();
        out.println("=== GAME ===");
        out.println("Available actions: color <value>, place <tileIndex>, pick <cardType> <cardName> <upper|lower>, extra-pick <cardType> <cardName>, end, skip");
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
}
