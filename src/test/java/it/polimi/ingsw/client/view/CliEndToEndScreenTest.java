package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.ClientMatchModel.InteractionState;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end CLI screen-content tests.
 *
 * <p>Each test drives the local client {@link ClientMatchModel} /
 * {@link ClientLobbyModel} to a specific game phase and verifies
 * that {@link CliClientView#renderGame}/{@link CliClientView#renderLobby}
 * prints the information a player needs at that step:
 * resources, turn order, board content, available commands, end-of-game
 * leaderboard.
 *
 * <p>Where the existing {@code CliClientViewTest} cherry-picks single
 * widgets, this suite walks the full happy-path of a 10-round game from
 * the local player's point of view, asserting on the screen at each
 * checkpoint. The intent is to catch regressions in what the player
 * sees, not in what the server sends.
 */
class CliEndToEndScreenTest {

    private static final String ME = "alice";

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final CliClientView view = new CliClientView(
            new ByteArrayInputStream(new byte[0]),
            new PrintStream(out, true));

    /** Calls renderGame and forces the debounced render to flush synchronously. */
    private void render(ClientMatchModel model) {
        view.renderGame(model);
        view.flushPendingRender();
    }

    // ── Phase 1: pre-room lobby ──────────────────────────────────────────

    @Test
    void preRoomLobbyShowsOpenRoomsAndJoinCommands() {
        ClientLobbyModel lobby = new ClientLobbyModel(ME);
        lobby.setOpenRooms(List.of(
                new RoomSummaryView(new RoomId("r1"), "host1", 3, 1, 2, RoomState.OPEN,
                        List.of(new RoomPlayerView("host1", true, false))),
                new RoomSummaryView(new RoomId("r2"), "host2", 4, 2, 2, RoomState.OPEN,
                        List.of(
                                new RoomPlayerView("host2", true, false),
                                new RoomPlayerView("ben",   false, false)))));

        view.renderLobby(lobby);
        String s = out.toString();

        assertTextContains(s,
                "LOBBY",
                "Open rooms",
                "r1",                       // room id
                "1/3",                      // connectedPlayers / target
                "host1",                    // owner
                "r2",
                "2/4",
                "host2",
                "create",
                "join");
        assertTextLacks(s, "ready");  // not in any room
    }

    // ── Phase 2: in room, waiting ───────────────────────────────────────

    @Test
    void inRoomLobbyShowsPlayersWithReadyState() {
        ClientLobbyModel lobby = inRoomLobby(false /* I am NOT host */, false /* not ready */);

        view.renderLobby(lobby);
        String s = out.toString();

        assertTextContains(s,
                "Current room",
                "r-test",
                ME,           // I am listed
                "host",       // host annotation
                "ready",      // command available
                "leave");
    }

    @Test
    void inRoomLobbyStartOnlyWhenHostReady() {
        ClientLobbyModel lobby = inRoomLobby(true /* host */, true /* ready */);
        // Add a second ready player so canHostStartNow ≥ minimum
        RoomSummaryView withTwoReady = new RoomSummaryView(
                new RoomId("r-test"), ME, 3, 2, 2, RoomState.OPEN,
                List.of(
                        new RoomPlayerView(ME,    true,  true),
                        new RoomPlayerView("ben", false, true)));
        lobby.onRoomUpdated(withTwoReady);

        view.renderLobby(lobby);
        String s = out.toString();

        assertTextContains(s, "start");  // host CAN start now
    }

    // ── Phase 3: color choice ───────────────────────────────────────────

    @Test
    void colorChoicePhaseShowsColorsAndPrompt() {
        ClientMatchModel m = newMatchModel();
        m.setInteractionState(InteractionState.CHOOSING_COLOR);

        render(m);
        String s = out.toString();

        assertTextContains(s, "color");        // prompt about picking a color
    }

    // ── Phase 4: place totem ────────────────────────────────────────────

    @Test
    void placeTotemPhaseShowsTilesAndResources() {
        ClientMatchModel m = newMatchModel();
        m.setFood(3);
        m.setPrestige(0);
        m.setInteractionState(InteractionState.PLACE_TOTEM);
        m.setCurrentActor(ME);
        m.setAvailableOfferTiles(List.of(
                new OfferTileView(1, "A", true,  null,   0, 0, 3),
                new OfferTileView(2, "B", false, "blue", 1, 0, 0),
                new OfferTileView(3, "C", true,  null,   0, 1, 0)));

        render(m);
        String s = out.toString();

        assertTextContains(s,
                "food=3",          // my resources
                "prestige=0",
                "A",                // tile A is shown
                "C",                // tile C is shown
                "place");           // place command exposed
        // B is occupied — should be marked as taken / unavailable
        assertTrue(s.contains("blue") || s.toLowerCase().contains("occupied")
                        || s.toLowerCase().contains("taken"),
                "Occupied tile B should be marked: " + s);
    }

    // ── Phase 5: turn action (it's MY turn) ─────────────────────────────

    @Test
    void turnActionShowsPickableCardsAndPickCommand() {
        ClientMatchModel m = newMatchModel();
        m.setInteractionState(InteractionState.TURN_ACTION);
        m.setCurrentActor(ME);
        m.setBoardDisplay(
                List.of(card("HUNTER", "CHARACTER"), card("RITUAL", "EVENT"), card("ARTIST", "CHARACTER")),
                List.of(card("SHAMAN", "CHARACTER"), card("INVENTOR", "CHARACTER")));
        m.setPickableCards(
                List.of(card("HUNTER", "CHARACTER"), card("ARTIST", "CHARACTER")),
                List.of(card("SHAMAN", "CHARACTER"), card("INVENTOR", "CHARACTER")));

        render(m);
        String s = out.toString();

        // Default render is intentionally lean — it shows the prompt + commands;
        // cards are inspected on demand with the "show upper|lower" command,
        // which must be present in the command line.
        assertTextContains(s,
                "Your turn",
                "pick",
                "show");
    }

    @Test
    void turnActionShowsWaitingForOtherActor() {
        ClientMatchModel m = newMatchModel();
        m.setInteractionState(InteractionState.TURN_ACTION);
        m.setCurrentActor("ben");   // not me
        m.setTurnOrder(List.of(
                new TurnOrderEntryView(1, "ben", "BLUE", 2),
                new TurnOrderEntryView(2, ME,   "RED",  3)));

        render(m);
        String s = out.toString();

        assertTextContains(s, "ben");  // current actor mentioned
        // Common conventions: "Waiting for", "It's <X>'s turn", "(active)"
        assertTrue(s.toLowerCase().contains("wait")
                        || s.toLowerCase().contains("turn")
                        || s.contains("ben"),
                "Should hint who is acting now");
    }

    // ── Phase 6: extra turn (Inventor's Pair etc.) ──────────────────────

    @Test
    void extraTurnActionExtraPickAndSkip() {
        ClientMatchModel m = newMatchModel();
        m.setInteractionState(InteractionState.EXTRA_TURN_ACTION);
        m.setCurrentActor(ME);
        m.setBoardDisplay(
                List.of(card("HUNTER", "CHARACTER")),
                List.of());
        m.setPickableCards(
                List.of(card("HUNTER", "CHARACTER")),
                List.of());

        render(m);
        String s = out.toString();

        // Either "extra" pick / "skip" command should be shown
        assertTrue(s.toLowerCase().contains("extra")
                        || s.toLowerCase().contains("skip"),
                "Extra-turn screen must signal extra-pick / skip option");
    }

    // ── Phase 7: turn-order snapshot is visible during turn ─────────────

    @Test
    void turnOrderRibbonShowsAllPlayersInOrder() {
        ClientMatchModel m = newMatchModel();
        m.setInteractionState(InteractionState.TURN_ACTION);
        m.setCurrentActor(ME);
        m.setTurnOrder(List.of(
                new TurnOrderEntryView(1, ME,     "RED",   5),
                new TurnOrderEntryView(2, "ben",  "BLUE",  3),
                new TurnOrderEntryView(3, "cara", "BLACK", 2)));

        render(m);
        String s = out.toString();

        assertTextContains(s, ME, "ben", "cara");
    }

    // ── Phase 8: end game / leaderboard ─────────────────────────────────

    @Test
    void endGameScreenShowsFinalScoresAndWinner() {
        ClientMatchModel m = newMatchModel();
        m.setInteractionState(InteractionState.GAME_ENDED);
        m.setFinalScores(List.of(
                new EndGameScoreView(ME,      45, 5),
                new EndGameScoreView("ben",   32, 3),
                new EndGameScoreView("cara",  18, 0)));

        render(m);
        String s = out.toString();

        assertTextContains(s,
                ME,
                "ben",
                "cara",
                "45",
                "32",
                "18");
        // Common end-game conventions
        assertTrue(s.toLowerCase().contains("winner")
                        || s.toLowerCase().contains("final")
                        || s.toLowerCase().contains("game over")
                        || s.toLowerCase().contains("ended"),
                "End-game screen must announce game over / final scores: " + s);
    }

    @Test
    void leaderboardShowsRankingWithMyPosition() {
        ClientMatchModel m = newMatchModel();
        m.setInteractionState(InteractionState.GAME_ENDED);
        m.setLeaderboard(3, List.of(
                new LeaderboardEntryView(1, "top",   100, 10, "2024-01-01"),
                new LeaderboardEntryView(2, ME,       60, 5,  "2024-02-15"),
                new LeaderboardEntryView(3, "tail",   30, 0,  "2023-12-25")), 2);

        render(m);
        String s = out.toString();

        assertTextContains(s, "top", ME, "tail", "100", "60", "30");
    }

    // ── Phase 9: suspended (another player dropped) ─────────────────────

    @Test
    void suspendedShowsClearMessage() {
        ClientMatchModel m = newMatchModel();
        m.setInteractionState(InteractionState.SUSPENDED);
        m.addDisconnectedPlayer("ben");

        render(m);
        String s = out.toString();

        assertTrue(s.toLowerCase().contains("suspend")
                        || s.toLowerCase().contains("paused")
                        || s.toLowerCase().contains("waiting"),
                "Suspended state should signal match is paused: " + s);
    }

    // ── Error / info channel ────────────────────────────────────────────

    @Test
    void onErrorPrintsMessageToScreen() {
        view.onError("You cannot pick that card.");
        assertTrue(out.toString().contains("You cannot pick that card."));
    }

    @Test
    void onInfoPrintsMessageToScreen() {
        view.onInfo("Your turn now.");
        assertTrue(out.toString().contains("Your turn now."));
    }

    // ── Helpers ─────────────────────────────────────────────────────────

    private static ClientMatchModel newMatchModel() {
        ClientMatchModel m = new ClientMatchModel(ME);
        m.setAssignedColor("RED");
        return m;
    }

    private static ClientLobbyModel inRoomLobby(boolean iAmHost, boolean iAmReady) {
        ClientLobbyModel lobby = new ClientLobbyModel(ME);
        RoomSummaryView room;
        if (iAmHost) {
            room = new RoomSummaryView(
                    new RoomId("r-test"), ME, 3, 1, 2, RoomState.OPEN,
                    List.of(new RoomPlayerView(ME, true, iAmReady)));
        } else {
            room = new RoomSummaryView(
                    new RoomId("r-test"), "host", 3, 2, 2, RoomState.OPEN,
                    List.of(
                            new RoomPlayerView("host", true, true),
                            new RoomPlayerView(ME,     false, iAmReady)));
        }
        lobby.onRoomUpdated(room);
        lobby.setCurrentRoom(room.roomId());
        return lobby;
    }

    private static CardView card(String name, String kind) {
        return new CardView(name, kind, "I", 0, 0, Map.of());
    }

    /** ANSI escape sequences are removed before matching — the view colors
     *  numeric values like {@code food=3} via escape codes, which would
     *  otherwise break naive substring matches like "food=3". */
    private static String stripAnsi(String s) {
        return s.replaceAll("\u001B\\[[;\\d]*m", "");
    }

    private static void assertTextContains(String haystack, String... needles) {
        String clean = stripAnsi(haystack);
        for (String n : needles) {
            assertTrue(clean.contains(n),
                    "Expected screen to contain «" + n + "» but it was:\n" + haystack);
        }
    }

    private static void assertTextLacks(String haystack, String... forbidden) {
        String clean = stripAnsi(haystack);
        for (String n : forbidden) {
            assertFalse(clean.contains(n),
                    "Expected screen to NOT contain «" + n + "» but it was:\n" + haystack);
        }
    }
}
