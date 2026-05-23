package it.polimi.ingsw.client.view.cli;

import java.util.List;
import java.util.Locale;

/**
 * Stateless ANSI-colour helper for the CLI view. Static utility — outside
 * the MVC graph: nothing observes it, nothing mutates it.
 */
public final class Printer {

    private Printer() {}

    private static final String ESC = "\u001B[";
    private static final String RESET = ESC + "0m";
    private static final String BOLD = ESC + "1m";
    private static final String DIM = ESC + "2m";

    private static final String FG_GREEN = ESC + "32m";
    private static final String FG_YELLOW = ESC + "33m";
    private static final String FG_BLUE = ESC + "34m";
    private static final String FG_BRIGHT_BLACK = ESC + "90m";
    private static final String FG_BRIGHT_RED = ESC + "91m";
    private static final String FG_BRIGHT_GREEN = ESC + "92m";
    private static final String FG_BRIGHT_YELLOW = ESC + "93m";
    private static final String FG_BRIGHT_CYAN = ESC + "96m";
    private static final String FG_BRIGHT_WHITE = ESC + "97m";

    /** Player-colour names in the order shown to the user during color choice. */
    public static final List<String> PLAYER_COLOR_NAMES =
            List.of("RED", "BLUE", "BLACK", "YELLOW", "WHITE");

    /** Active-prompt glyph — "▶ Your turn." prefix. */
    public static final String ICON_PROMPT = "▶";
    /** Compact current-actor row marker — "► " in the turn-order list. */
    public static final String ICON_CURRENT = "► ";
    /** Passive wait glyph — "⏳ Waiting for X". */
    public static final String ICON_WAITING = "⏳";
    /** Game-over banner glyph. */
    public static final String ICON_GAME_ENDED = "🏁";
    /** "You are here" marker in the turn-order list. */
    public static final String ICON_YOU_MARKER = "← you";
    /** Vertical bar used as inline separator in the player footer. */
    public static final String SEP_BAR = "│";

    /** Suspended-match banner. */
    public static final String BANNER_SUSPENDED = "*** MATCH SUSPENDED ***";
    /** Game section banner. */
    public static final String BANNER_GAME = "═══ GAME ═══";

    /** Wraps {@code text} with the given ANSI codes and a trailing reset. */
    private static String wrap(String text, String... codes) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String c : codes) sb.append(c);
        sb.append(text).append(RESET);
        return sb.toString();
    }

    /** Player-colour name in the matching ANSI fg. BLACK → bright black (grey). */
    public static String playerColor(String colorName) {
        if (colorName == null) return "?";
        String code = switch (colorName.toUpperCase(Locale.ROOT)) {
            case "RED" -> FG_BRIGHT_RED;
            case "BLUE" -> FG_BLUE;
            case "BLACK" -> FG_BRIGHT_BLACK;
            case "YELLOW" -> FG_BRIGHT_YELLOW;
            case "WHITE" -> FG_BRIGHT_WHITE;
            default -> "";
        };
        return code.isEmpty() ? colorName : wrap(colorName, code);
    }

    /** Bright-green bold — "▶ Your turn." style. */
    public static String myTurn(String text) { return wrap(text, BOLD, FG_BRIGHT_GREEN); }

    /** Yellow — "⏳ Waiting for X" passive prompts. */
    public static String waitingTurn(String text) { return wrap(text, FG_YELLOW); }

    /** Cyan — "(hint: …)" lines. */
    public static String hint(String text) { return wrap(text, FG_BRIGHT_CYAN); }

    /** Bright-red — error lines. */
    public static String error(String text) { return wrap(text, FG_BRIGHT_RED); }

    /** Dim grey — section labels. */
    public static String label(String text) { return wrap(text, DIM); }

    /** Bright-yellow + bold — numeric values. */
    public static String value(int n) { return wrap(Integer.toString(n), BOLD, FG_BRIGHT_YELLOW); }

    /** Bright-cyan + bold — section banner. */
    public static String banner(String text) { return wrap(text, BOLD, FG_BRIGHT_CYAN); }

    /** Grey horizontal rule of the given width. */
    public static String separator(int width) {
        return wrap("─".repeat(Math.max(0, width)), FG_BRIGHT_BLACK);
    }

    /** Bold-no-colour — names in body text. */
    public static String emph(String text) { return wrap(text, BOLD); }

    /** Green — "free" tiles, "ready" players, positive states. */
    public static String available(String text) { return wrap(text, FG_GREEN); }
}
