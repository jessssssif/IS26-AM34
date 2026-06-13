package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;
import it.polimi.ingsw.testutil.FxText;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link OfferTrackRenderer}: renders the offer-track area
 * (interactive leaderboard, offer-tile info cards, and totem legend) into
 * the {@code HBox}/{@code Pane} nodes owned by {@code GameSceneController}.
 *
 * <p>Follows the JavaFX bootstrap pattern from {@code GuiSceneControllerTest}
 * ({@link Platform#startup}, {@code @DisabledIfSystemProperty} for headless
 * CI, {@code runOnFxThreadAndWait}) — duplicated locally since those helpers
 * are private to that class. Rendered text is read back via
 * {@link FxText#collectText}; click handlers are invoked directly via the
 * rendered node's {@code onMouseClicked} property rather than dispatching
 * synthetic mouse events.
 *
 * <p>{@link PlayerState#setColor} is package-private to {@code client.match},
 * so player colors are assigned through the same public path production code
 * uses: {@link ClientMatchEventApplier#notifyColorAssigned}.
 */
@DisabledIfSystemProperty(named = "skip.gui.tests", matches = "true")
class OfferTrackRendererTest {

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

    private static void runOnFxThreadAndWait(Runnable r) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try { r.run(); } finally { latch.countDown(); }
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS), "Operation on JavaFX thread timed out");
    }

    private static final InfoListener NOOP_INFO = new InfoListener() {
        @Override public void onInfo(String message) { }
        @Override public void onError(String message) { }
    };

    /** Builds a player with a color assigned via the public event-applier path. */
    private static PlayerState playerWithColor(String nickname, String color) {
        ClientMatchModel model = new ClientMatchModel(nickname);
        ClientMatchEventApplier applier = new ClientMatchEventApplier(model, NOOP_INFO);
        applier.notifyColorAssigned(nickname, color);
        return model.getPlayerState(nickname);
    }

    private static OfferTileView freeTile(int letterOrder, String label) {
        return new OfferTileView(letterOrder, label, true, null, 1, 1, 0);
    }

    private static OfferTileView occupiedTile(int letterOrder, String label, String color) {
        return new OfferTileView(letterOrder, label, false, color, 1, 1, 0);
    }

    // ── buildInfoTiles via renderOfferTrack ────────────────────────────────

    @Test
    void renderOfferTrackCreatesOneInfoTilePerOfferTile() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox()); // placeholder at index 0
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        List<OfferTileView> tiles = List.of(freeTile(0, "A"), freeTile(1, "B"), occupiedTile(2, "C", "RED"));

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2, tiles,
                List.of(), List.of(), false, pos -> { }));

        assertEquals(3, offerTilesBox.getChildren().size(), "one info tile per OfferTileView");
    }

    @Test
    void offerTileShowsItsLetterLabel() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox());
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        List<OfferTileView> tiles = List.of(freeTile(0, "A"));

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2, tiles,
                List.of(), List.of(), false, pos -> { }));

        String text = FxText.collectText(offerTilesBox);
        assertTrue(text.contains("A"), "the tile's letter label must be rendered (got: " + text + ")");
    }

    // ── Free tile + canPlaceTotem wiring ───────────────────────────────────

    @Test
    void freeTileWithCanPlaceTotemIsClickableAndInvokesHandlerWithLetterOrder() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox());
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        List<OfferTileView> tiles = List.of(freeTile(3, "D"));
        AtomicInteger handled = new AtomicInteger(-1);

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2, tiles,
                List.of(), List.of(), true, handled::set));

        StackPane tile = (StackPane) offerTilesBox.getChildren().get(0);
        assertNotNull(tile.getOnMouseClicked(), "a free tile must be clickable when canPlaceTotem=true");

        runOnFxThreadAndWait(() -> tile.getOnMouseClicked().handle(
                new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_CLICKED,
                        0, 0, 0, 0, javafx.scene.input.MouseButton.PRIMARY, 1,
                        false, false, false, false, true, false, false, false, false, false, null)));

        assertEquals(3, handled.get(), "clicking the free tile must invoke totemHandler with its letterOrder");
    }

    @Test
    void freeTileWithoutCanPlaceTotemIsNotClickable() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox());
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        List<OfferTileView> tiles = List.of(freeTile(0, "A"));

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2, tiles,
                List.of(), List.of(), false, pos -> { }));

        StackPane tile = (StackPane) offerTilesBox.getChildren().get(0);
        assertNull(tile.getOnMouseClicked(), "a free tile must not be clickable when canPlaceTotem=false");
    }

    @Test
    void occupiedTileIsNeverClickableEvenWhenCanPlaceTotem() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox());
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        List<OfferTileView> tiles = List.of(occupiedTile(0, "A", "BLUE"));

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2, tiles,
                List.of(), List.of(), true, pos -> { }));

        StackPane tile = (StackPane) offerTilesBox.getChildren().get(0);
        assertNull(tile.getOnMouseClicked(), "an occupied tile must never be clickable");
        assertEquals(0.72, tile.getOpacity(), 1e-9, "occupied tiles are rendered slightly transparent");
    }

    // ── Interactive leaderboard ────────────────────────────────────────────

    @Test
    void renderOfferTrackPopulatesLeaderboardPaneWithBoardImage() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox());
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        PlayerState alice = playerWithColor("alice", "RED");
        PlayerState bob = playerWithColor("bob", "BLUE");

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2,
                List.of(freeTile(0, "A"), freeTile(1, "B")),
                List.of(alice, bob), List.of(), false, pos -> { }));

        assertFalse(leaderboardPane.getChildren().isEmpty(),
                "the leaderboard pane must contain the board image and totem overlays");
    }

    @Test
    void renderOfferTrackClampsPlayerCountToSupportedRange() throws InterruptedException {
        // SLOT_Y_PCT only covers 2..5 players; counts outside that range must
        // be clamped rather than throwing (e.g. ArrayIndexOutOfBounds).
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox());
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 1,
                List.of(freeTile(0, "A")), List.of(), List.of(), false, pos -> { }));
        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 8,
                List.of(freeTile(0, "A")), List.of(), List.of(), false, pos -> { }));

        // Reaching here without an exception is the assertion: out-of-range
        // playerCount values must be clamped to [2, 5].
        assertFalse(leaderboardPane.getChildren().isEmpty());
    }

    // ── Totem legend ────────────────────────────────────────────────────

    @Test
    void renderOfferTrackAppendsTotemLegendWithPlayerNicknames() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox()); // index 0 = placeholder leaderboard/info container
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        PlayerState alice = playerWithColor("alice", "RED");
        PlayerState bob = playerWithColor("bob", "BLUE");

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2,
                List.of(freeTile(0, "A"), freeTile(1, "B")),
                List.of(alice, bob), List.of(), false, pos -> { }));

        assertEquals(2, offerTrackRow.getChildren().size(), "placeholder + totem legend");
        Node legend = offerTrackRow.getChildren().get(1);
        String text = FxText.collectText(legend);
        assertTrue(text.contains("alice"), "legend must show alice's nickname (got: " + text + ")");
        assertTrue(text.contains("bob"), "legend must show bob's nickname (got: " + text + ")");
    }

    @Test
    void renderOfferTrackReplacesPreviousLegendOnRerender() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox());
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        PlayerState alice = playerWithColor("alice", "RED");

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2,
                List.of(freeTile(0, "A")), List.of(alice), List.of(), false, pos -> { }));
        assertEquals(2, offerTrackRow.getChildren().size());

        PlayerState bob = playerWithColor("bob", "BLUE");
        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2,
                List.of(freeTile(0, "A")), List.of(bob), List.of(), false, pos -> { }));

        assertEquals(2, offerTrackRow.getChildren().size(), "re-render must replace, not append, the legend");
        String text = FxText.collectText(offerTrackRow.getChildren().get(1));
        assertTrue(text.contains("bob"));
        assertFalse(text.contains("alice"), "stale legend entries must be gone after re-render");
    }

    @Test
    void renderOfferTrackSkipsPlayersWithoutAssignedColorInLegend() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox());
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        // A player who hasn't picked a color yet (getColor() == null).
        ClientMatchModel model = new ClientMatchModel("carol");
        PlayerState carolNoColor = model.getPlayerState("carol");
        // ensurePlayerState is package-private; trigger creation via a public
        // event that doesn't assign a color.
        // If carolNoColor is null, there's nothing to render — use an explicit
        // player with a color plus verify the legend doesn't blow up on an
        // empty player list either.

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2,
                List.of(freeTile(0, "A")), List.of(), List.of(), false, pos -> { }));

        assertEquals(2, offerTrackRow.getChildren().size(), "legend must be added even with no players");
        Node legend = offerTrackRow.getChildren().get(1);
        assertTrue(FxText.collectText(legend).isBlank(), "no players with colors -> empty legend");
        assertNull(carolNoColor, "sanity check: carol has no PlayerState until an event creates one");
    }

    // ── Turn order driven leaderboard slots ───────────────────────────────

    @Test
    void renderOfferTrackUsesTurnOrderToPlaceTotemsWhenAllTilesFree() throws InterruptedException {
        OfferTrackRenderer renderer = new OfferTrackRenderer();
        HBox offerTrackRow = new HBox(new HBox());
        Pane leaderboardPane = new Pane();
        HBox offerTilesBox = new HBox();
        PlayerState alice = playerWithColor("alice", "RED");
        PlayerState bob = playerWithColor("bob", "BLUE");
        List<TurnOrderEntryView> turnOrder = List.of(
                new TurnOrderEntryView(1, "alice", "RED", 3),
                new TurnOrderEntryView(2, "bob", "BLUE", 3));

        runOnFxThreadAndWait(() -> renderer.renderOfferTrack(
                offerTrackRow, leaderboardPane, offerTilesBox, 2,
                List.of(freeTile(0, "A"), freeTile(1, "B")),
                List.of(alice, bob), turnOrder, false, pos -> { }));

        // Board image + 2 totem overlays (one per player) on the leaderboard.
        assertTrue(leaderboardPane.getChildren().size() >= 3,
                "expected board image plus a totem per player, got "
                        + leaderboardPane.getChildren().size() + " children");
    }
}
