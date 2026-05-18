package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Walkthrough test: runs a complete 2-player game through the
 * {@link GameStateController} for the full 10 rounds, and at each
 * round-end snapshots what the local player would see in the CLI.
 *
 * <p>This is the integration counterpart of {@link CliEndToEndScreenTest}
 * (which verifies single-phase screens with hand-built models): here
 * the model is mutated from the server's game state via a small
 * in-process bridge so we exercise the END-TO-END contract — server
 * advances → screen shows the right info.
 *
 * <p>Assertions per round are intentionally loose: this is about
 * making sure the CLI doesn't crash, doesn't print empty screens, and
 * reflects the round's resources/turn-order. Phase-specific format
 * checks already live in {@link CliEndToEndScreenTest}.
 */
class FullGameCliWalkthroughTest {

    private static final Color[] COLORS = {Color.RED, Color.BLUE, Color.BLACK, Color.YELLOW, Color.WHITE};

    @Test
    void twoPlayerTenRoundsScreenCoherence() {
        // ── Build a 2-player game ──────────────────────────────────────
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        List<Player> players = setup.players;
        String me = players.get(0).getNickname();

        Recorder rec = new Recorder();
        GameStateController ctrl = new GameStateController(players, dashboard, rec);

        for (int i = 0; i < playerCount; i++) {
            ctrl.handleColorChoice(players.get(i).getNickname(), COLORS[i]);
        }

        // ── Local CLI view + model the player sees ─────────────────────
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        CliClientView view = new CliClientView(
                new ByteArrayInputStream(new byte[0]), new PrintStream(out, true));
        ClientMatchModel localModel = new ClientMatchModel(me);
        localModel.setAssignedColor(COLORS[0].name());
        // Same client-side pipeline production uses: server messages reach
        // the view through the applier, not through direct setter calls.
        ClientMatchEventApplier applier = new ClientMatchEventApplier(localModel,
                new InfoListener() {
                    public void onInfo(String m) {}
                    public void onError(String m) {}
                });

        int observedRounds = 0;
        // ── Drive the game, snapshot CLI every round ───────────────────
        for (int round = 0; round < 15 && !rec.saw("GAME_ENDED"); round++) {
            // Phase 1 — totem placement (in turn order)
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> prompt = rec.consume("PLACE_YOUR_TOTEM");
                if (prompt == null) break;
                String nick = (String) prompt.get("recipient");
                dashboard.getOfferTrace().getOfferCards().stream()
                        .filter(dashboard::isOfferCardFree).findFirst()
                        .ifPresent(tile -> ctrl.handleTotemPlacement(nick, tile));
            }
            // Phase 2 — actions in offer-track order
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> turn = rec.consume("YOUR_TURN");
                if (turn == null) break;
                String nick = (String) turn.get("recipient");
                Player p = findPlayer(players, nick);
                OfferCard tile = dashboard.getOfferCardForPlayer(p);
                if (tile == null) continue;

                for (int u = 0; u < tile.getPicksFromUpper(); u++) {
                    dashboard.getUpperRowTotal().stream()
                            .filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> ctrl.handleCardPick(nick, c, true));
                }
                for (int l = 0; l < tile.getPicksFromLower(); l++) {
                    dashboard.getLowerRowTotal().stream()
                            .filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> ctrl.handleCardPick(nick, c, false));
                }
                ctrl.handleTurnEnd(nick);
            }

            // Round resolution is now gated behind per-player acks.
            for (Player p : players) {
                ctrl.handleNextRoundAck(p.getNickname());
            }

            // ── Bridge: mirror the server state into the client model ──
            mirrorPlayerStateToClient(applier, players);
            assertCliRenderIsCoherent(view, out, localModel, round);

            observedRounds++;
        }

        // ── Final game-over screen ─────────────────────────────────────
        assertTrue(rec.saw("GAME_ENDED"),
                "Game must end within 15 rounds; ended after " + observedRounds);
        bridgeFinalScores(applier, players);
        out.reset();
        view.renderGame(localModel);
        view.flushPendingRender();
        String endScreen = out.toString();

        assertTrue(endScreen.toLowerCase().contains("final")
                        || endScreen.toLowerCase().contains("winner")
                        || endScreen.toLowerCase().contains("ended")
                        || endScreen.contains("GAME_ENDED"),
                "End-game CLI must show game-over indicator, got: " + endScreen);
        // The local player's nickname should be on the end screen
        assertTrue(endScreen.contains(me),
                "End-game CLI must show the local player's score line");
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    /**
     * Pushes the relevant per-player state through the same event applier
     * the network transport uses in production. notifyFoodChanged /
     * notifyPrestigeChanged on the local nickname update both the top-level
     * model snapshot (isForMe) and the per-player state used by the panels.
     */
    private static void mirrorPlayerStateToClient(ClientMatchEventApplier applier,
                                                  List<Player> players) {
        for (Player p : players) {
            applier.notifyFoodChanged(p.getNickname(), p.getFood());
            applier.notifyPrestigeChanged(p.getNickname(), p.getPrestige());
        }
        List<TurnOrderEntryView> turnOrder = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            String color = p.getColor() != null ? p.getColor().name() : "?";
            turnOrder.add(new TurnOrderEntryView(i + 1, p.getNickname(), color, p.getFood()));
        }
        applier.notifyGameStarted(turnOrder);
    }

    private static void bridgeFinalScores(ClientMatchEventApplier applier, List<Player> players) {
        List<EndGameScoreView> scores = players.stream()
                .map(p -> new EndGameScoreView(p.getNickname(), p.getPrestige(), p.getFood()))
                .sorted(Comparator.comparingInt(EndGameScoreView::prestige).reversed())
                .toList();
        applier.notifyGameEnded(scores);
    }

    /** Asserts the CLI didn't crash and reflects the current state. */
    private static void assertCliRenderIsCoherent(CliClientView view, ByteArrayOutputStream out,
                                                  ClientMatchModel model, int round) {
        out.reset();
        view.renderGame(model);
        view.flushPendingRender();
        String screen = out.toString();
        // The view colours numeric values via ANSI escapes — strip before substring matching.
        String clean = screen.replaceAll("\u001B\\[[;\\d]*m", "");

        assertFalse(clean.isBlank(),
                "Round " + round + ": CLI must not be blank — got empty screen");
        assertTrue(clean.contains("food=" + model.getFood()),
                "Round " + round + ": CLI must reflect current food=" + model.getFood()
                        + " — got:\n" + screen);
        assertTrue(clean.contains("prestige=" + model.getPrestige()),
                "Round " + round + ": CLI must reflect current prestige=" + model.getPrestige()
                        + " — got:\n" + screen);
    }

    private static Player findPlayer(List<Player> players, String nickname) {
        for (Player p : players) if (p.getNickname().equals(nickname)) return p;
        throw new AssertionError("Player not found: " + nickname);
    }

    /** Captures events as raw maps, the same shape FullGameSimulationTest uses. */
    private static class Recorder implements EventHandler {
        private final List<Map<String, Object>> all = new ArrayList<>();
        private final Map<String, Object> current = new LinkedHashMap<>();

        @Override public void addEvent(String key, Object value) {
            current.put(key, value);
        }
        @Override public void sendAllEvents() {
            if (current.isEmpty()) return;
            all.add(new LinkedHashMap<>(current));
            current.clear();
        }
        @SuppressWarnings("SameParameterValue")
        boolean saw(String eventName) {
            return all.stream().anyMatch(m -> eventName.equals(m.get("event")));
        }
        /** Pops and returns the FIRST occurrence of the event by name. */
        Map<String, Object> consume(String eventName) {
            for (int i = 0; i < all.size(); i++) {
                if (eventName.equals(all.get(i).get("event"))) {
                    return all.remove(i);
                }
            }
            return null;
        }
    }
}
