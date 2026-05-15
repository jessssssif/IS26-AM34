package it.polimi.ingsw;

import it.polimi.ingsw.client.bootstrap.ClientMain;
import it.polimi.ingsw.server.bootstrap.ServerMain;

import java.util.Arrays;

/**
 * Single-jar entry point. The first argument selects the mode
 * ({@code server} or {@code client}); the remaining arguments are
 * forwarded to the chosen entry point.
 *
 * <p>Examples:
 * <pre>
 *   java -jar am34.jar server
 *   java -jar am34.jar client --gui --rmi --host=localhost --port=1099
 *   java -jar am34.jar client --cli
 * </pre>
 *
 * <p>This class does not extend {@link javafx.application.Application},
 * so the JVM accepts it as Main-Class even without the JavaFX modules on
 * the module-path. JavaFX is launched downstream by
 * {@code JavaFXApp.main} via {@code ClientMain}.
 */
public final class App {

    private App() {}

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            usage();
            System.exit(1);
        }
        String mode = args[0].toLowerCase();
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        switch (mode) {
            case "server" -> ServerMain.main(rest);
            case "client" -> ClientMain.main(rest);
            default -> {
                System.err.println("Unknown mode: " + args[0]);
                usage();
                System.exit(1);
            }
        }
    }

    private static void usage() {
        System.err.println("Usage:");
        System.err.println("  java -jar am34.jar server [server args...]");
        System.err.println("  java -jar am34.jar client [client args...]");
    }
}