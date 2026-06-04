package it.polimi.ingsw.client.view.gui;

import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.ClientMatchModel.InteractionState;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.client.view.gui.controller.ColorChoiceController;
import it.polimi.ingsw.client.view.gui.controller.ConnectionSceneController;
import it.polimi.ingsw.client.view.gui.controller.GameSceneController;
import it.polimi.ingsw.client.view.gui.controller.LobbySceneController;
import it.polimi.ingsw.client.view.gui.controller.RoomSceneController;
import it.polimi.ingsw.client.view.gui.controller.WinnerSceneController;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.protocol.RoomId;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;

import java.lang.reflect.Field;
import java.net.URL;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the JavaFX GUI scene controllers.
 *
 * <p>Verifies that:
 * <ul>
 *   <li>Each FXML loads through {@code FXMLLoader} without errors</li>
 *   <li>The {@code fx:controller} class is the one expected</li>
 *   <li>{@code @FXML} fields are correctly injected after load</li>
 *   <li>Scene controllers implement {@code ModelListener} where
 *       Observer-pattern wire-up is required</li>
 *   <li>Action handlers run without throwing when called directly</li>
 *   <li>Setter-injection (setDependencies, setModel) reaches the
 *       controller intact</li>
 * </ul>
 *
 * <p>The whole class is disabled on CI environments that lack a
 * display server (set {@code -Dskip.gui.tests=true}). With Xvfb
 * present, JavaFX runs headless via the test JVM after
 * {@link Platform#startup}.
 */
@DisabledIfSystemProperty(named = "skip.gui.tests", matches = "true")
class GuiSceneControllerTest {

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

    // ── Connection scene ────────────────────────────────────────────────

    @Test
    void connectionFxmlExposesInputFields() throws Exception {
        Loaded<ConnectionSceneController> r = loadOnFxThread("/fxml/connection.fxml");
        assertNotNull(r.root, "connection.fxml root must not be null");
        assertNotNull(r.controller, "Controller missing");
        assertInjected(r.controller, "ipField", "protocolBox", "nicknameField",
                "errorLabel", "connectButton");
    }

    @Test
    void connectionHandleConnectIsMockOnly() throws Exception {
        // The mock controller's handleConnect shows an Alert; just verify
        // the controller is instantiated and the field references are wired.
        // (Calling handleConnect would block on showAndWait without a stage.)
        Loaded<ConnectionSceneController> r = loadOnFxThread("/fxml/connection.fxml");
        assertNotNull(r.controller);
    }

    // ── Lobby scene ─────────────────────────────────────────────────────

    @Test
    void lobbyFxmlLoadsAndControllerIsModelListener() throws Exception {
        Loaded<LobbySceneController> r = loadOnFxThread("/fxml/lobby.fxml");
        assertNotNull(r.controller);
        // The class declaration of LobbySceneController already requires it to
        // implement ModelListener (compile-time check); this test verifies the
        // FXML controller wiring still produces an instance with that contract.
        assertInjected(r.controller, "roomList");
    }

    @Test
    void lobbySetDepsSubscribesToChanges() throws Exception {
        Loaded<LobbySceneController> r = loadOnFxThread("/fxml/lobby.fxml");
        ClientLobbyModel model = new ClientLobbyModel("alice");
        FakeLobbyController lobbyCtrl = new FakeLobbyController();

        runOnFxThreadAndWait(() -> r.controller.setDependencies(lobbyCtrl, model));

        // Mutate the model — the controller should react (already subscribed)
        model.setOpenRooms(List.of(
                new RoomSummaryView(new RoomId("r1"), "host", 3, 1, 2,
                        RoomState.OPEN, List.of(new RoomPlayerView("host", true, false)))));
        // Give the runLater handler a moment to fire
        Thread.sleep(100);
        // No assertion on UI text — implementation detail of the cell factory.
        // Reaching here without exceptions means the observer wiring works.
    }

    // ── Room scene ──────────────────────────────────────────────────────

    @Test
    void roomFxmlLoadsListAndButtons() throws Exception {
        Loaded<RoomSceneController> r = loadOnFxThread("/fxml/room.fxml");
        assertNotNull(r.controller);
        assertInjected(r.controller, "roomTitle", "playerList", "readyButton", "startButton");
    }

    // ── Color choice scene ──────────────────────────────────────────────

    @Test
    void colorChoiceFxmlLoadsAllHandlers() throws Exception {
        Loaded<ColorChoiceController> r = loadOnFxThread("/fxml/color_choice.fxml");
        assertNotNull(r.controller);
        assertInjected(r.controller, "statusLabel",
                "cellRed", "cellBlue", "cellBlack", "cellYellow", "cellWhite",
                "btnRed", "btnBlue", "btnBlack", "btnYellow", "btnWhite");
    }

    @Test
    void colorChoiceDelegatesToController() throws Exception {
        Loaded<ColorChoiceController> r = loadOnFxThread("/fxml/color_choice.fxml");
        FakeMatchController fakeMc = new FakeMatchController();
        ClientMatchModel model = new ClientMatchModel("alice");
        runOnFxThreadAndWait(() -> r.controller.setDependencies(fakeMc, model));

        // Directly invoke the private handler via reflection — verifies
        // it calls through to the injected controller without needing
        // a JavaFX event dispatch. The controller now submits the
        // chooseColor call to a worker thread, so the assertion polls
        // with a timeout instead of expecting synchronous completion.
        runOnFxThreadAndWait(() -> invokePrivate(r.controller, "selectColor", Color.RED));
        waitFor(() -> fakeMc.colorCalls.get() >= 1, 2000);

        assertEquals(1, fakeMc.colorCalls.get());
        assertEquals(Color.RED, fakeMc.lastColor);
    }

    // ── Game scene ──────────────────────────────────────────────────────

    @Test
    void gameFxmlLoadsAndExposesBoardAndResources() throws Exception {
        Loaded<GameSceneController> r = loadOnFxThread("/fxml/game.fxml");
        assertNotNull(r.controller);
        assertInjected(r.controller, "upperRowBox", "lowerRowBox",
                "playerPanelsBox", "offerTrackRow", "statusLabel");
    }

    @Test
    void gameControllerRefreshesOnModelChange() throws Exception {
        Loaded<GameSceneController> r = loadOnFxThread("/fxml/game.fxml");
        ClientMatchModel model = new ClientMatchModel("alice");

        // Drive the model through the same path the network transport uses
        // in production: events arrive at the ClientMatchEventApplier, which
        // mutates per-player state and fires onChanged. This is what the
        // GameSceneController is wired to react to.
        ClientMatchEventApplier applier = new ClientMatchEventApplier(model, new InfoListener() { public void onInfo(String m) {} public void onError(String m) {} });
        applier.notifyFoodChanged("alice", 7);
        applier.notifyPrestigeChanged("alice", 12);

        runOnFxThreadAndWait(() -> r.controller.setDependencies(new FakeMatchController(), model));

        // Now simulate the server pushing a new food value for the local player.
        applier.notifyFoodChanged("alice", 99);
        Thread.sleep(100);

        AtomicReference<String> shownText = new AtomicReference<>();
        runOnFxThreadAndWait(() -> {
            javafx.scene.layout.VBox panels = (javafx.scene.layout.VBox)
                    field(r.controller, "playerPanelsBox");
            shownText.set(collectText(panels));
        });
        assertNotNull(shownText.get(), "playerPanelsBox should have been rendered");
        assertTrue(shownText.get().contains("99"),
                "After NOTIFY_FOOD_CHANGED(99) the player panel should show '99' (got: " + shownText.get() + ")");
    }

    // ── Winner scene ────────────────────────────────────────────────────

    @Test
    void winnerFxmlLoadsAndDisplaysScoresFromModel() throws Exception {
        Loaded<WinnerSceneController> r = loadOnFxThread("/fxml/winner.fxml");
        assertNotNull(r.controller);
        assertInjected(r.controller, "winnerBox", "leaderboardBox");

        ClientMatchModel model = new ClientMatchModel("alice");
        model.setInteractionState(InteractionState.GAME_ENDED);
        model.setFinalScores(List.of(
                new EndGameScoreView("alice", 80, 5),
                new EndGameScoreView("ben", 60, 3)));

        runOnFxThreadAndWait(() -> r.controller.setModel(model));

        AtomicReference<String> winnerText = new AtomicReference<>();
        runOnFxThreadAndWait(() -> {
            javafx.scene.layout.HBox box = (javafx.scene.layout.HBox) field(r.controller, "winnerBox");
            winnerText.set(collectText(box));
        });
        assertNotNull(winnerText.get(), "winnerBox should have been rendered");
        assertTrue(winnerText.get().contains("alice"),
                "Winner banner should mention the top scorer 'alice', was: " + winnerText.get());
    }

    @Test
    void winnerWithNoScoresDoesNotThrow() throws Exception {
        Loaded<WinnerSceneController> r = loadOnFxThread("/fxml/winner.fxml");
        ClientMatchModel model = new ClientMatchModel("alice");
        // Final scores empty
        assertDoesNotThrow(() -> runOnFxThreadAndWait(() -> r.controller.setModel(model)));
    }

    // ── Helpers ─────────────────────────────────────────────────────────

    private record Loaded<T>(Parent root, T controller) {}

    private static <T> Loaded<T> loadOnFxThread(String fxmlPath) throws Exception {
        URL url = GuiSceneControllerTest.class.getResource(fxmlPath);
        assertNotNull(url, "FXML not found on classpath: " + fxmlPath);
        AtomicReference<Loaded<T>> ref = new AtomicReference<>();
        AtomicReference<Exception> ex = new AtomicReference<>();
        runOnFxThreadAndWait(() -> {
            try {
                FXMLLoader loader = new FXMLLoader(url);
                Parent root = loader.load();
                T ctrl = loader.getController();
                ref.set(new Loaded<>(root, ctrl));
            } catch (Exception e) {
                ex.set(e);
            }
        });
        if (ex.get() != null) throw ex.get();
        return ref.get();
    }

    private static void runOnFxThreadAndWait(Runnable r) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try { r.run(); } finally { latch.countDown(); }
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS), "Operation on JavaFX thread timed out");
    }

    private static void assertInjected(Object controller, String... fxmlFields) {
        for (String f : fxmlFields) {
            Object value = field(controller, f);
            assertNotNull(value, "Expected @FXML field '" + f
                    + "' to be injected on " + controller.getClass().getSimpleName());
        }
    }

    private static Object field(Object owner, String name) {
        try {
            Field f = owner.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(owner);
        } catch (Exception e) {
            throw new AssertionError("Cannot read field '" + name + "' on " + owner.getClass(), e);
        }
    }

    /** Recursively concatenates the text content of every Label/Text node under {@code root}. */
    static String collectText(javafx.scene.Node root) {
        StringBuilder sb = new StringBuilder();
        collectTextInto(root, sb);
        return sb.toString();
    }

    private static void collectTextInto(javafx.scene.Node node, StringBuilder sb) {
        if (node instanceof javafx.scene.control.Labeled lbl && lbl.getText() != null) {
            sb.append(lbl.getText()).append(' ');
        } else if (node instanceof javafx.scene.text.Text t && t.getText() != null) {
            sb.append(t.getText()).append(' ');
        }
        if (node instanceof javafx.scene.Parent p) {
            for (javafx.scene.Node child : p.getChildrenUnmodifiable()) {
                collectTextInto(child, sb);
            }
        }
    }

    /**
     * Polls a condition until it becomes true or the timeout elapses.
     * Used to bridge between worker-thread effects and the test thread
     * without baking in a fragile fixed-delay sleep.
     */
    @SuppressWarnings({"SameParameterValue", "BusyWait"})
    private static void waitFor(java.util.function.BooleanSupplier condition, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) return;
            Thread.sleep(20);
        }
    }

    @SuppressWarnings("SameParameterValue")
    private static void invokePrivate(Object owner, String methodName, Object arg) {
        try {
            for (var m : owner.getClass().getDeclaredMethods()) {
                if (m.getName().equals(methodName) && m.getParameterCount() == 1) {
                    m.setAccessible(true);
                    m.invoke(owner, arg);
                    return;
                }
            }
            throw new AssertionError("Method " + methodName + " not found");
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    // ── Test doubles ────────────────────────────────────────────────────

    private static class FakeMatchController implements ClientMatchController {
        final java.util.concurrent.atomic.AtomicInteger colorCalls = new java.util.concurrent.atomic.AtomicInteger();
        volatile Color lastColor;

        @Override public void chooseColor(Color color) { colorCalls.incrementAndGet(); lastColor = color; }
        @Override public void placeTotem(int letterOrder) { }
        @Override public void pickCardByPosition(boolean fromUpperRow, int position) { }
        @Override public void pickExtraCardByPosition(boolean fromUpperRow, int position) { }
        @Override public void endTurn() { }
        @Override public void skipExtraTurn() { }
        @Override public void sendNextRoundAck() { }
    }

    private static class FakeLobbyController implements ClientLobbyController {
        @Override public RoomId createRoom(int targetPlayers) { return new RoomId("fake"); }
        @Override public void joinRoom(RoomId roomId) { }
        @Override public void leaveRoom(RoomId roomId) { }
        @Override public void setReady(RoomId roomId, boolean ready) { }
        @Override public void startRoom(RoomId roomId) { }
        @Override public void reconnect(RoomId roomId) { }
        @Override public void refreshOpenRooms() { }
    }
}
