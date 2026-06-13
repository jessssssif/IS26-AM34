package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.testutil.FxText;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link CardRowRenderer}: renders the upper/lower card rows in
 * the game scene into an {@link HBox}, delegating pick clicks back to the
 * caller via a {@code BiConsumer<Boolean, Integer>}.
 *
 * <p>Follows the JavaFX bootstrap pattern from {@code GuiSceneControllerTest}
 * ({@link Platform#startup}, {@code @DisabledIfSystemProperty} for headless
 * CI, {@code runOnFxThreadAndWait}) — duplicated locally since those helpers
 * are private to that class. Rendered text is read back via
 * {@link FxText#collectText} and click handlers are invoked directly through
 * the rendered node's {@code onAction}/{@code onMouseClicked} properties
 * rather than dispatching synthetic mouse events.
 */
@DisabledIfSystemProperty(named = "skip.gui.tests", matches = "true")
class CardRowRendererTest {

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

    private static CardView characterCard(String name) {
        return new CardView(name, "CHARACTER", "I", null, null, Map.of("playersNumber", "2"));
    }

    private static CardView eventCard(String name) {
        return new CardView(name, "EVENT", "I", null, null, Map.of());
    }

    // ── Empty / null input ──────────────────────────────────────────────

    @Test
    void renderCardRowWithNullListClearsBoxAndAddsNothing() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();

        runOnFxThreadAndWait(() -> {
            box.getChildren().add(new javafx.scene.control.Label("stale"));
            renderer.renderCardRow(box, null, Set.of(), true, true);
        });

        assertTrue(box.getChildren().isEmpty(), "a null card list must clear the box and render nothing");
    }

    @Test
    void renderCardRowWithEmptyListClearsBoxAndAddsNothing() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();

        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, List.of(), Set.of(), true, true));

        assertTrue(box.getChildren().isEmpty());
    }

    // ── Basic rendering ──────────────────────────────────────────────────

    @Test
    void renderCardRowProducesOneTileNodePerNonNullCard() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();
        List<CardView> cards = List.of(characterCard("ARTIST"), characterCard("PICKER"));

        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, cards, Set.of(), true, true));

        assertEquals(2, box.getChildren().size(), "one tile per card in the list");
    }

    @Test
    void renderCardRowSkipsNullSlotsInTheCardList() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();
        List<CardView> cards = java.util.Arrays.asList(characterCard("ARTIST"), null, characterCard("PICKER"));

        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, cards, Set.of(), true, true));

        assertEquals(2, box.getChildren().size(), "null slots must not produce a tile");
    }

    @Test
    void renderCardRowShowsFallbackLabelWhenNoImageResourceMatches() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();
        CardView unknownCard = characterCard("UNKNOWN_CARD_NAME");

        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, List.of(unknownCard), Set.of(), true, true));

        String text = FxText.collectText(box);
        assertTrue(text.contains("UNKNOWN CARD NAME"),
                "fallback tile must show the card name with underscores replaced by spaces (got: " + text + ")");
    }

    @Test
    void renderCardRowClearsPreviouslyRenderedChildren() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();

        runOnFxThreadAndWait(() -> renderer.renderCardRow(box,
                List.of(characterCard("ARTIST"), characterCard("PICKER")), Set.of(), true, true));
        assertEquals(2, box.getChildren().size());

        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, List.of(characterCard("ARTIST")), Set.of(), true, true));

        assertEquals(1, box.getChildren().size(), "re-rendering must clear stale tiles first");
    }

    // ── Event-first ordering ─────────────────────────────────────────────

    @Test
    void renderCardRowPlacesEventCardsBeforeCharacterCards() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();
        // Use an EVENT name with no matching image resource so the fallback
        // label (which prints the card name) lets us identify the tile.
        List<CardView> cards = List.of(characterCard("ARTIST"), eventCard("UNKNOWN_EVENT"), characterCard("PICKER"));

        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, cards, Set.of(), true, true));

        assertEquals(3, box.getChildren().size());
        Node firstTile = box.getChildren().get(0);
        String firstText = FxText.collectText(firstTile);
        assertTrue(firstText.contains("UNKNOWN EVENT"), "event card must be sorted first (got: " + firstText + ")");
    }

    // ── Pickable vs non-pickable styling and click wiring ─────────────────

    @Test
    void pickableCardWhenCanPickHasClickableOverlayInvokingHandler() throws InterruptedException {
        AtomicBoolean handlerFromUpper = new AtomicBoolean();
        AtomicInteger handlerPosition = new AtomicInteger(-1);
        BiConsumer<Boolean, Integer> pickHandler = (up, pos) -> {
            handlerFromUpper.set(up);
            handlerPosition.set(pos);
        };
        CardRowRenderer renderer = new CardRowRenderer(pickHandler);
        HBox box = new HBox();
        CardView card = characterCard("ARTIST");

        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, List.of(card), Set.of("ARTIST"), true, true));

        StackPane tile = (StackPane) box.getChildren().get(0);
        Button overlay = findOverlayButton(tile);
        assertNotNull(overlay, "overlay button expected for pickable card");

        runOnFxThreadAndWait(overlay::fire);

        assertTrue(handlerFromUpper.get(), "fromUpper=true must be passed through");
        assertEquals(1, handlerPosition.get(), "position is 1-based");
    }

    @Test
    void pickableCardWhenCanPickIsFalseHasNoClickableOverlay() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();
        CardView card = characterCard("ARTIST");

        // The card is in `pickable`, but canPick=false must still suppress the overlay.
        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, List.of(card), Set.of("ARTIST"), true, false));

        StackPane tile = (StackPane) box.getChildren().get(0);
        assertNull(findOverlayButton(tile), "no overlay button when canPick=false");
        assertEquals(0.50, tile.getOpacity(), 1e-9, "non-clickable tile must be dimmed");
    }

    @Test
    void nonPickableCardHasNoClickableOverlayAndIsDimmed() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();
        CardView card = characterCard("ARTIST");

        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, List.of(card), Set.of(), true, true));

        StackPane tile = (StackPane) box.getChildren().get(0);
        assertNull(findOverlayButton(tile), "card not in the pickable set must have no overlay");
        assertEquals(0.50, tile.getOpacity(), 1e-9);
    }

    @Test
    void renderCardRowDefaultsNullPickableSetToEmpty() throws InterruptedException {
        CardRowRenderer renderer = new CardRowRenderer((up, pos) -> { });
        HBox box = new HBox();
        CardView card = characterCard("ARTIST");

        // pickable == null must not throw (renderer substitutes an empty set).
        runOnFxThreadAndWait(() -> renderer.renderCardRow(box, List.of(card), null, true, true));

        StackPane tile = (StackPane) box.getChildren().get(0);
        assertNull(findOverlayButton(tile));
    }

    // ── pickableNames ────────────────────────────────────────────────────

    @Test
    void pickableNamesCollectsAllNonNullCardNames() {
        List<CardView> cards = java.util.Arrays.asList(characterCard("ARTIST"), null, characterCard("PICKER"));

        Set<String> names = CardRowRenderer.pickableNames(cards);

        assertEquals(Set.of("ARTIST", "PICKER"), names);
    }

    @Test
    void pickableNamesReturnsEmptySetForNullList() {
        assertTrue(CardRowRenderer.pickableNames(null).isEmpty());
    }

    // ── Helpers ─────────────────────────────────────────────────────────

    /** Finds the clickable overlay {@link Button} inside a tile's StackPane, if present. */
    private static Button findOverlayButton(StackPane tile) {
        for (Node child : tile.getChildren()) {
            if (child instanceof Button button) {
                return button;
            }
        }
        return null;
    }
}
