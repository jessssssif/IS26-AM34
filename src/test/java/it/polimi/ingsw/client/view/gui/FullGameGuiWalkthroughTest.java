package it.polimi.ingsw.client.view.gui;

import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.view.gui.controller.GameSceneController;
import it.polimi.ingsw.client.view.gui.controller.WinnerSceneController;
import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;

import java.lang.reflect.Field;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full-game JavaFX walkthrough: drives a 2-player game for 10 rounds
 * through the server-side {@link GameStateController}, mirrors the
 * local player's state onto a {@link ClientMatchModel} after each
 * round, and verifies the {@link GameSceneController}'s labels
 * follow along.
 *
 * <p>Disabled when {@code -Dskip.gui.tests=true} (CI without display).
 *
 * <p>This complements {@link GuiSceneControllerTest} — that one tests
 * each scene in isolation; this one tests that the scene's Observer
 * wiring survives a full 10-round game and reflects the final state.
 */
@DisabledIfSystemProperty(named = "skip.gui.tests", matches = "true")
class FullGameGuiWalkthroughTest {

    private static final Color[] COLORS = {Color.RED, Color.BLUE, Color.BLACK, Color.YELLOW, Color.WHITE};
    private static volatile boolean fxStarted = false;

    @BeforeAll
    static void initToolkit() throws InterruptedException {
        if (fxStarted) return;
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
            assertTrue(latch.await(5, TimeUnit.SECONDS), "JavaFX toolkit failed to start");
            fxStarted = true;
        } catch (IllegalStateException alreadyStarted) {
            fxStarted = true;
        }
    }

    @Test
    void twoPlayerTenRoundsLabelsUpdate() throws Exception {
        // ── Server side ────────────────────────────────────────────────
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

        // ── Client side: GameScene + model + event applier ─────────────
        Loaded<GameSceneController> game = load("/fxml/game.fxml");
        ClientMatchModel model = new ClientMatchModel(me);
        model.setAssignedColor(COLORS[0].name());
        ClientMatchEventApplier applier = new ClientMatchEventApplier(model, new InfoListener() { public void onInfo(String m) {} public void onError(String m) {} });
        runOnFx(() -> game.controller.setDependencies(new NoopMatchController(), model));

        // ── Drive the game ─────────────────────────────────────────────
        int observedRounds = 0;
        for (int round = 0; round < 15 && !rec.saw("GAME_ENDED"); round++) {
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> prompt = rec.consume("PLACE_YOUR_TOTEM");
                if (prompt == null) break;
                String nick = (String) prompt.get("recipient");
                dashboard.getOfferTrace().getOfferCards().stream()
                        .filter(dashboard::isOfferCardFree).findFirst()
                        .ifPresent(tile -> ctrl.handleTotemPlacement(nick, tile));
            }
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

            for (Player p : players) {
                ctrl.handleNextRoundAck(p.getNickname());
            }

            // Mirror per-player state into the client model via the same
            // event applier the network transport uses in production.
            Player local = findPlayer(players, me);
            int newFood = local.getFood();
            int newPrestige = local.getPrestige();
            runOnFx(() -> {
                model.setFood(newFood);
                model.setPrestige(newPrestige);
                for (Player p : players) {
                    applier.notifyFoodChanged(p.getNickname(), p.getFood());
                    applier.notifyPrestigeChanged(p.getNickname(), p.getPrestige());
                }
            });

            // Drain JavaFX's runLater queue: the model listeners enqueue
            // label-update tasks that run AFTER our setFood/setPrestige
            // returns. Submitting a noop on the FX thread and waiting for
            // it forces those queued tasks to complete first (FIFO).
            runOnFx(() -> { });

            // Read the controller's player panels and assert they reflect the values
            AtomicReference<String> panelsText = new AtomicReference<>();
            runOnFx(() -> {
                javafx.scene.layout.VBox panels = (javafx.scene.layout.VBox)
                        field(game.controller, "playerPanelsBox");
                panelsText.set(GuiSceneControllerTest.collectText(panels));
            });
            assertNotNull(panelsText.get(),
                    "Round " + round + ": playerPanelsBox should be rendered");
            assertTrue(panelsText.get().contains(String.valueOf(newFood)),
                    "Round " + round + ": player panels must contain food=" + newFood
                            + " — got: " + panelsText.get());
            assertTrue(panelsText.get().contains(String.valueOf(newPrestige)),
                    "Round " + round + ": player panels must contain prestige=" + newPrestige
                            + " — got: " + panelsText.get());

            observedRounds++;
        }

        assertTrue(rec.saw("GAME_ENDED"), "Game must end within 15 rounds");
        assertTrue(observedRounds >= 1, "At least one round must have run");

        // ── End-game: switch to winner scene with final scores ─────────
        Loaded<WinnerSceneController> winner = load("/fxml/winner.fxml");
        List<EndGameScoreView> finalScores = players.stream()
                .map(p -> new EndGameScoreView(p.getNickname(), p.getPrestige(), p.getFood()))
                .toList();
        runOnFx(() -> {
            applier.notifyGameEnded(finalScores);
            winner.controller.setModel(model);
        });

        // The top scorer (highest prestige, tie-break by food) must appear on screen.
        EndGameScoreView top = finalScores.stream()
                .min((a, b) -> {
                    int byPrestige = Integer.compare(b.prestige(), a.prestige());
                    return byPrestige != 0 ? byPrestige : Integer.compare(b.food(), a.food());
                })
                .orElseThrow();
        AtomicReference<String> winnerText = new AtomicReference<>();
        runOnFx(() -> {
            javafx.scene.layout.HBox box = (javafx.scene.layout.HBox)
                    field(winner.controller, "winnerBox");
            winnerText.set(GuiSceneControllerTest.collectText(box));
        });
        assertNotNull(winnerText.get(), "winnerBox should have been rendered");
        assertTrue(winnerText.get().contains(top.nickname()),
                "Winner banner must mention the top scorer '" + top.nickname()
                        + "', got: " + winnerText.get());
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private record Loaded<T>(Parent root, T controller) {}

    private static <T> Loaded<T> load(String fxmlPath) throws Exception {
        URL url = FullGameGuiWalkthroughTest.class.getResource(fxmlPath);
        assertNotNull(url, "FXML not found: " + fxmlPath);
        AtomicReference<Loaded<T>> ref = new AtomicReference<>();
        AtomicReference<Exception> ex = new AtomicReference<>();
        runOnFx(() -> {
            try {
                FXMLLoader loader = new FXMLLoader(url);
                Parent root = loader.load();
                T ctrl = loader.getController();
                ref.set(new Loaded<>(root, ctrl));
            } catch (Exception e) { ex.set(e); }
        });
        if (ex.get() != null) throw ex.get();
        return ref.get();
    }

    private static void runOnFx(Runnable r) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> { try { r.run(); } finally { latch.countDown(); } });
        assertTrue(latch.await(5, TimeUnit.SECONDS), "JavaFX thread operation timed out");
    }

    private static Object field(Object owner, String name) {
        try {
            Field f = owner.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(owner);
        } catch (Exception e) {
            throw new AssertionError("Cannot read field '" + name + "'", e);
        }
    }

    private static Player findPlayer(List<Player> players, String nick) {
        for (Player p : players) if (p.getNickname().equals(nick)) return p;
        throw new AssertionError("Player not found: " + nick);
    }

    private static class Recorder implements EventHandler {
        private final List<Map<String, Object>> all = new ArrayList<>();
        private final Map<String, Object> current = new LinkedHashMap<>();
        @Override public void addEvent(String key, Object value) { current.put(key, value); }
        @Override public void sendAllEvents() {
            if (current.isEmpty()) return;
            all.add(new LinkedHashMap<>(current));
            current.clear();
        }
        @SuppressWarnings("SameParameterValue")
        boolean saw(String eventName) {
            return all.stream().anyMatch(m -> eventName.equals(m.get("event")));
        }
        Map<String, Object> consume(String eventName) {
            for (int i = 0; i < all.size(); i++) {
                if (eventName.equals(all.get(i).get("event"))) return all.remove(i);
            }
            return null;
        }
    }

    private static class NoopMatchController implements ClientMatchController {
        @Override public void chooseColor(Color color) { }
        @Override public void placeTotem(int letterOrder) { }
        @Override public void pickCardByPosition(boolean fromUpperRow, int position) { }
        @Override public void pickExtraCardByPosition(boolean fromUpperRow, int position) { }
        @Override public void endTurn() { }
        @Override public void skipExtraTurn() { }
        @Override public void sendNextRoundAck() { }
    }
}
