package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import java.net.URL;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Renders the offer track area:
 * <ul>
 *   <li><b>Interactive leaderboard</b> — the board image with totem overlays at each
 *       slot position. During PLACE_TOTEM turns, free slots show a clickable button.</li>
 *   <li><b>Offer tile info cards</b> — the landscape cards showing what each slot
 *       grants (picks from upper/lower, food bonus). These are display-only; the
 *       actual placement click is on the leaderboard.</li>
 *   <li><b>Totem legend</b> — small totem + nickname legend for all players.</li>
 * </ul>
 *
 * <p>Totem-placement clicks are delegated to {@link GameSceneController} via
 * the {@code totemHandler} callback so that network calls stay in the controller.
 */
class OfferTrackRenderer {

    /**
     * Shared height for both the leaderboard and the offer tile cards,
     * so they appear aligned at the same vertical size.
     */
    private static final double TRACK_HEIGHT = 118.0;

    static final double TILE_W = 70;
    static final double TILE_H = TRACK_HEIGHT;

    //da rivedere ==> posizione di totem su Leadboard
    private static final double[][] SLOT_Y_PCT = {
            /* 2 players */ { 20.0, 40.0 },
            /* 3 players */ { 20.0, 37.0, 54.0 },
            /* 4 players */ { 8.0, 27.0, 46.0, 65.0 },
            /* 5 players */ { 10.0, 26.0, 42.0, 58.0, 74.0 },
    };

    /**
     * Tracks which slots have already been animated (key = "letterOrder_color").
     * Prevents re-animating totems on every model refresh; only newly placed
     * totems get the pop-in effect. Cleared when a slot is freed so the
     * animation replays if the same slot is occupied again.
     */
    private final Set<String> animatedSlots = new HashSet<>();

    OfferTrackRenderer() {}

    // ── Public API ─────────────────────────────────────────────────────────────

    /**
     * Renders the full offer-track area: the interactive leaderboard
     * ({@link #buildInteractiveLeaderboard}), the offer-tile info cards
     * ({@link #buildInfoTiles}), and the totem legend
     * ({@link #buildTotemLegend}, replacing any previous legend at index 1 of
     * {@code offerTrackRow}).
     *
     * @param offerTrackRow    container holding the leaderboard pane (index 0)
     *                         and the totem legend (index 1, replaced each call)
     * @param leaderboardPane  pane populated with the board image + totem overlays
     * @param offerTilesBox    container populated with one info card per offer tile
     * @param playerCount      number of players, used to pick the board image and
     *                          slot layout ({@link #SLOT_Y_PCT}), clamped to [2,5]
     * @param tiles            current state of every offer tile (free/occupied)
     * @param allPlayerStates  every player's state, for totem colours/positions
     * @param turnOrder        current turn order, mapping each player's colour to
     *                          an initial leaderboard slot
     * @param canPlaceTotem    {@code true} if this player must place their totem
     *                         this turn — makes free offer tiles clickable
     * @param totemHandler     invoked with the chosen tile's
     *                         {@link OfferTileView#letterOrder()} when the player
     *                         clicks a free, placeable tile; delegates back to
     *                         {@code GameSceneController#handlePlaceTotem}
     */
    void renderOfferTrack(HBox offerTrackRow, Pane leaderboardPane,
                          HBox offerTilesBox, int playerCount,
                          List<OfferTileView> tiles,
                          List<PlayerState> allPlayerStates,
                          List<TurnOrderEntryView> turnOrder,
                          boolean canPlaceTotem,
                          Consumer<Integer> totemHandler) {
        buildInteractiveLeaderboard(leaderboardPane, playerCount, tiles, turnOrder, allPlayerStates);
        buildInfoTiles(offerTilesBox, tiles, canPlaceTotem, totemHandler);

        if (offerTrackRow.getChildren().size() > 1)
            offerTrackRow.getChildren().remove(1);
        offerTrackRow.getChildren().add(buildTotemLegend(allPlayerStates));
    }

    // ── Interactive leaderboard ────────────────────────────────────────────────

    /**
     * Populates {@code pane} with the board background image and totem overlays.
     * <ul>
     *   <li>Occupied offer tiles → totem at the corresponding letter-order slot
     *       (letterOrder 0 = topmost slot = tile A = first to act next round).</li>
     *   <li>Initial random positions (before anyone has placed on offer tiles) →
     *       sourced from {@code turnOrder} entries whose position has no occupied
     *       offer tile yet.</li>
     * </ul>
     */
    private void buildInteractiveLeaderboard(Pane pane, int numPlayers,
                                             List<OfferTileView> tiles,
                                             List<TurnOrderEntryView> turnOrder,
                                             List<PlayerState> allPlayerStates) {
        pane.getChildren().clear();
        int n = Math.max(2, Math.min(5, numPlayers));

        URL boardUrl = getClass().getResource(
                "/images/LeadBoard/leadboardFor" + n + "Player.png");
        if (boardUrl == null) return;

        Image boardImg = GameImageLoader.image(boardUrl);
        // Fix height to TRACK_HEIGHT; derive width from the image aspect ratio
        double displayH = TRACK_HEIGHT;
        double displayW = (boardImg.getWidth() > 0)
                ? TRACK_HEIGHT * boardImg.getWidth() / boardImg.getHeight()
                : TRACK_HEIGHT * 0.55;   // safe fallback ~55% aspect

        pane.setPrefSize(displayW, displayH);
        pane.setMinSize(displayW, displayH);
        pane.setMaxSize(displayW, displayH);

        ImageView boardIv = new ImageView(boardImg);
        boardIv.setFitWidth(displayW);
        boardIv.setFitHeight(displayH);
        boardIv.setPreserveRatio(false);
        pane.getChildren().add(boardIv);

        double cx = displayW / 2.0+6;
        double[] yPcts = SLOT_Y_PCT[n - 2];

        // Check how many offer tiles are occupied this round
        long occupiedCount = tiles.stream().filter(t -> !t.free()).count();

        // Build a color → 0-based slot index map from turnOrder.
        // TurnOrderEntryView.position() is 1-based (server sends i+1), so subtract 1.
        java.util.Map<String, Integer> colorSlot = new java.util.HashMap<>();
        for (TurnOrderEntryView entry : turnOrder) {
            if (entry.color() != null) {
                colorSlot.put(entry.color().toLowerCase(), entry.position() - 1);
            }
        }

        if (occupiedCount > 0) {
            // Mid-round: totems placed on offer cards disappear from the leaderboard —
            // they are already shown on the offer card itself.
            // Only players who have NOT placed yet remain visible on the leaderboard.
            java.util.Set<String> placedColors = new java.util.HashSet<>();
            for (OfferTileView tile : tiles) {
                if (!tile.free() && tile.occupiedByColor() != null) {
                    placedColors.add(tile.occupiedByColor().toLowerCase());
                }
            }
            // Clear animation cache for placed colors so they re-animate next round
            animatedSlots.removeIf(key -> {
                int sep = key.indexOf('_');
                String c = sep >= 0 ? key.substring(sep + 1).toLowerCase() : "";
                return placedColors.contains(c);
            });

            record TotemEntry(String color, int slot, double cy) {}
            java.util.List<TotemEntry> toRender = new java.util.ArrayList<>();
            int fallbackSlot = 0;
            for (PlayerState ps : allPlayerStates) {
                if (ps.getColor() == null) continue;
                String col = ps.getColor().toLowerCase();
                if (placedColors.contains(col)) continue;
                int slot = colorSlot.getOrDefault(col, fallbackSlot);
                fallbackSlot = slot + 1;
                if (slot < 0 || slot >= yPcts.length) continue;
                toRender.add(new TotemEntry(ps.getColor(), slot, displayH * yPcts[slot] / 100.0));
            }
            // Add bottom slots first so top slots render on top of them
            toRender.sort(Comparator.comparingInt(TotemEntry::slot));
            for (TotemEntry e : toRender)
                addLeaderboardTotem(pane, e.color(), e.slot(), cx, e.cy());
        } else {
            // Start of round (all tiles free): show every player on the leaderboard.
            record TotemEntry(String color, int slot, double cy) {}
            java.util.List<TotemEntry> toRender = new java.util.ArrayList<>();
            int fallbackSlot = 0;
            for (PlayerState ps : allPlayerStates) {
                if (ps.getColor() == null) continue;
                String col = ps.getColor().toLowerCase();
                int slot = colorSlot.getOrDefault(col, fallbackSlot);
                fallbackSlot = slot + 1;
                if (slot < 0 || slot >= yPcts.length) continue;
                toRender.add(new TotemEntry(ps.getColor(), slot, displayH * yPcts[slot] / 100.0));
            }
            // Add bottom slots first so top slots render on top of them
            toRender.sort(Comparator.comparingInt(TotemEntry::slot));
            for (TotemEntry e : toRender)
                addLeaderboardTotem(pane, e.color(), e.slot(), cx, e.cy());
        }
    }

    /**
     * Adds a totem image on the leaderboard at ranking position {@code rankPos}.
     * Newly placed totems get a brief bounce animation (scale 1.0 → 1.15 → 1.0).
     */
    private void addLeaderboardTotem(Pane pane, String color, int rankPos,
                                     double cx, double cy) {
        URL totemUrl = getClass().getResource(
                "/images/Totem/totem_" + color.toLowerCase() + ".png");

        javafx.scene.Node totemNode;
        if (totemUrl != null) {
            ImageView totemIv = new ImageView(GameImageLoader.image(totemUrl));
            totemIv.setFitHeight(34);
            totemIv.setPreserveRatio(true);
            totemIv.setLayoutX(cx - 17);
            totemIv.setLayoutY(cy - 17);
            totemNode = totemIv;
        } else {
            // Fallback: colored rectangle so the totem is always visible
            Rectangle rect = new Rectangle(22, 28);
            try {
                rect.setFill(Color.web(GameImageLoader.colorHex(color)));
            } catch (Exception ignored) {
                rect.setFill(Color.GRAY);
            }
            rect.setStroke(Color.WHITE);
            rect.setStrokeWidth(1.5);
            rect.setArcWidth(4);
            rect.setArcHeight(4);
            rect.setLayoutX(cx - 11);
            rect.setLayoutY(cy - 14);
            totemNode = rect;
        }

        pane.getChildren().add(totemNode);

        // Bounce animation only the first time this position+color combination appears
        String key = rankPos + "_" + color;
        if (animatedSlots.add(key)) {
            ScaleTransition expand = new ScaleTransition(Duration.millis(200), totemNode);
            expand.setToX(1.15);
            expand.setToY(1.15);
            ScaleTransition settle = new ScaleTransition(Duration.millis(100), totemNode);
            settle.setToX(1.0);
            settle.setToY(1.0);
            new SequentialTransition(expand, settle).play();
        }
    }

    // ── Info-only offer tiles ──────────────────────────────────────────────────

    /** Renders the offer tile landscape cards. Free tiles are clickable during PLACE_TOTEM. */
    private void buildInfoTiles(HBox offerTilesBox, List<OfferTileView> tiles,
                                boolean canPlaceTotem, Consumer<Integer> totemHandler) {
        offerTilesBox.getChildren().clear();
        offerTilesBox.setAlignment(Pos.CENTER_LEFT);
        for (OfferTileView tile : tiles) {
            offerTilesBox.getChildren().add(buildOfferTile(tile, canPlaceTotem, totemHandler));
        }
    }

    /**
     * Builds a single offer-tile info card: the tile's background image
     * (from {@code /images/OfferCard/}), an occupant totem overlay if
     * {@link OfferTileView#free()} is {@code false}, the letter label, and a
     * tooltip summarizing the tile's grants (upper/lower picks, food bonus,
     * occupancy).
     *
     * <p>Styling/behaviour depends on state: occupied tiles are bordered in
     * the occupant's colour and dimmed; free tiles are clickable (green
     * border, invokes {@code totemHandler} with
     * {@link OfferTileView#letterOrder()}) only if {@code canPlaceTotem} is
     * {@code true}, otherwise shown with a plain dim border.
     *
     * @param tile          the offer tile to render
     * @param canPlaceTotem {@code true} if this player must place their totem this turn
     * @param totemHandler  click callback for free, placeable tiles
     * @return the assembled tile node
     */
    private Node buildOfferTile(OfferTileView tile, boolean canPlaceTotem,
                                Consumer<Integer> totemHandler) {
        StackPane pane = new StackPane();
        pane.setPrefSize(TILE_W, TILE_H);
        pane.setMaxSize(TILE_W, TILE_H);

        URL tileUrl = getClass().getResource(
                "/images/OfferCard/offercard_" + tile.letterLabel() + ".png");
        if (tileUrl != null) {
            ImageView iv = new ImageView(GameImageLoader.image(tileUrl));
            iv.setFitWidth(TILE_W);
            iv.setFitHeight(TILE_H);
            iv.setPreserveRatio(false);
            pane.getChildren().add(iv);
        } else {
            Rectangle rect = new Rectangle(TILE_W, TILE_H);
            rect.setFill(Color.web("#3a2810"));
            rect.setStroke(Color.web("#a07030"));
            pane.getChildren().add(rect);
        }

        // Totem overlay on occupied tiles
        if (!tile.free() && tile.occupiedByColor() != null) {
            URL totemUrl = getClass().getResource(
                    "/images/Totem/totem_" + tile.occupiedByColor().toLowerCase() + ".png");
            if (totemUrl != null) {
                ImageView totemIv = new ImageView(GameImageLoader.image(totemUrl));
                totemIv.setFitHeight(38);
                totemIv.setPreserveRatio(true);
                StackPane.setAlignment(totemIv, Pos.TOP_CENTER);
                StackPane.setMargin(totemIv, new Insets(3, 0, 0, 0));
                pane.getChildren().add(totemIv);
            }
        }
        // Letter label
        Label letter = new Label(tile.letterLabel());
        letter.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 12;"
                + "-fx-background-color: rgba(0,0,0,0.6); -fx-padding: 2 6;");
        StackPane.setAlignment(letter, Pos.BOTTOM_CENTER);
        pane.getChildren().add(letter);

        // Tooltip with pick info
        String tt = tile.letterLabel()
                + "  ↑" + tile.picksFromUpper() + "  ↓" + tile.picksFromLower()
                + (tile.foodAction() != 0 ? "  food:" + tile.foodAction() : "")
                + (tile.free() ? "  [FREE]" : "  [" + tile.occupiedByColor() + "]");
        Tooltip.install(pane, new Tooltip(tt));

        // Visual border by occupancy state; free tiles are clickable during PLACE_TOTEM
        if (!tile.free()) {
            pane.setStyle("-fx-border-color: "
                    + GameImageLoader.colorHex(tile.occupiedByColor())
                    + "; -fx-border-width: 2;");
            pane.setOpacity(0.72);
        } else if (canPlaceTotem) {
            pane.setStyle("-fx-border-color: #44ff44; -fx-border-width: 3; -fx-cursor: hand;");
            pane.setOpacity(1.0);
            pane.setOnMouseClicked(e -> {
                if (totemHandler != null) totemHandler.accept(tile.letterOrder());
            });
        } else {
            pane.setStyle("-fx-border-color: #4a3010; -fx-border-width: 1;");
            pane.setOpacity(1.0);
        }

        return pane;
    }

    // ── Totem legend ───────────────────────────────────────────────────────────

    /**
     * Small VBox showing each player's totem image with their nickname, one
     * row per entry of {@code players} that has a non-null
     * {@link PlayerState#getColor()}. Used to identify totem colours on the
     * leaderboard regardless of slot position.
     *
     * @param players every player's current state
     * @return the assembled legend node
     */
    private Node buildTotemLegend(List<PlayerState> players) {
        VBox legend = new VBox(6);
        legend.setAlignment(Pos.TOP_LEFT);
        legend.setStyle("-fx-padding: 4 0 0 50;");
        for (PlayerState ps : players) {
            if (ps.getColor() == null) continue;
            HBox row = new HBox(6);
            row.setAlignment(Pos.CENTER_LEFT);
            URL totemUrl = getClass().getResource(
                    "/images/Totem/totem_" + ps.getColor().toLowerCase() + ".png");
            if (totemUrl != null) {
                ImageView iv = new ImageView(GameImageLoader.image(totemUrl));
                iv.setFitHeight(28);
                iv.setPreserveRatio(true);
                row.getChildren().add(iv);
            }
            Label lbl = new Label(ps.getNickname());
            lbl.setStyle("-fx-text-fill: #dddddd; -fx-font-size: 11;");
            row.getChildren().add(lbl);
            legend.getChildren().add(row);
        }
        return legend;
    }
}
