package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.shared.match.view.OfferTileView;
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
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.net.URL;
import java.util.List;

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

    private static final double BOARD_DISPLAY_W = 120.0;

    static final double TILE_W = 70;
    static final double TILE_H = 103;

    /**
     * Slot Y-positions as a percentage of the displayed board height, calibrated
     * from the actual leadboardForXPlayer.png files.
     * Index = letterOrder (0 = top/best slot, N-1 = bottom/penalty slot).
     */
    private static final double[][] SLOT_Y_PCT = {
        /* 2 players */ { 35.0, 57.0 },
        /* 3 players */ { 25.0, 45.0, 65.0 },
        /* 4 players */ { 18.0, 38.0, 56.0, 77.0 },
        /* 5 players */ { 15.0, 31.0, 47.0, 63.0, 79.0 },
    };

    OfferTrackRenderer() {}

    // ── Public API ─────────────────────────────────────────────────────────────

    void renderOfferTrack(HBox offerTrackRow, Pane leaderboardPane,
                          HBox offerTilesBox, int playerCount,
                          List<OfferTileView> tiles,
                          List<PlayerState> allPlayerStates) {
        buildInteractiveLeaderboard(leaderboardPane, playerCount, tiles);
        buildInfoTiles(offerTilesBox, tiles);

        // Totem legend: always the second child of offerTrackRow
        if (offerTrackRow.getChildren().size() > 1)
            offerTrackRow.getChildren().remove(1);
        offerTrackRow.getChildren().add(buildTotemLegend(allPlayerStates));
    }

    // ── Interactive leaderboard ────────────────────────────────────────────────

    /**
     * Populates {@code pane} with the board background image and per-slot
     * overlays: totem images for occupied slots, clickable buttons for
     * free slots during a PLACE_TOTEM turn.
     */
    private void buildInteractiveLeaderboard(Pane pane, int numPlayers,
                                              List<OfferTileView> tiles) {
        pane.getChildren().clear();
        int n = Math.max(2, Math.min(5, numPlayers));

        URL boardUrl = getClass().getResource(
                "/images/LeadBoard/leadboardFor" + n + "Player.png");
        if (boardUrl == null) return;

        Image boardImg = new Image(boardUrl.toExternalForm());
        double displayH = BOARD_DISPLAY_W * boardImg.getHeight() / boardImg.getWidth();

        pane.setPrefSize(BOARD_DISPLAY_W, displayH);
        pane.setMinSize(BOARD_DISPLAY_W, displayH);
        pane.setMaxSize(BOARD_DISPLAY_W, displayH);

        ImageView boardIv = new ImageView(boardImg);
        boardIv.setFitWidth(BOARD_DISPLAY_W);
        boardIv.setFitHeight(displayH);
        boardIv.setPreserveRatio(false);
        pane.getChildren().add(boardIv);

        double cx = BOARD_DISPLAY_W / 2.0;
        double[] yPcts = SLOT_Y_PCT[n - 2];

        for (OfferTileView tile : tiles) {
            int order = tile.letterOrder();
            if (order < 0 || order >= yPcts.length) continue;
            double cy = displayH * yPcts[order] / 100.0;
            addSlotOverlay(pane, tile, cx, cy);
        }
    }

    /** Adds a totem image centered on (cx, cy) if the slot is occupied. */
    private void addSlotOverlay(Pane pane, OfferTileView tile, double cx, double cy) {
        if (tile.free() || tile.occupiedByColor() == null) return;
        URL totemUrl = getClass().getResource(
                "/images/Totem/totem_" + tile.occupiedByColor().toLowerCase() + ".png");
        if (totemUrl == null) return;
        ImageView totemIv = new ImageView(new Image(totemUrl.toExternalForm()));
        totemIv.setFitHeight(34);
        totemIv.setPreserveRatio(true);
        totemIv.setLayoutX(cx - 17);
        totemIv.setLayoutY(cy - 17);
        pane.getChildren().add(totemIv);
    }

    // ── Info-only offer tiles ──────────────────────────────────────────────────

    /** Renders the offer tile landscape cards as display-only (not clickable). */
    private void buildInfoTiles(HBox offerTilesBox, List<OfferTileView> tiles) {
        offerTilesBox.getChildren().clear();
        offerTilesBox.setAlignment(Pos.CENTER_LEFT);
        for (OfferTileView tile : tiles) {
            offerTilesBox.getChildren().add(buildOfferTile(tile));
        }
    }

    private Node buildOfferTile(OfferTileView tile) {
        StackPane pane = new StackPane();
        pane.setPrefSize(TILE_W, TILE_H);
        pane.setMaxSize(TILE_W, TILE_H);

        URL tileUrl = getClass().getResource(
                "/images/OfferCard/offercard_" + tile.letterLabel() + ".png");
        if (tileUrl != null) {
            ImageView iv = new ImageView(new Image(tileUrl.toExternalForm()));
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
                ImageView totemIv = new ImageView(new Image(totemUrl.toExternalForm()));
                totemIv.setFitHeight(38);
                totemIv.setPreserveRatio(true);
                StackPane.setAlignment(totemIv, Pos.TOP_CENTER);
                StackPane.setMargin(totemIv, new Insets(14, 0, 0, 0));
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

        // Visual border by occupancy state
        if (!tile.free()) {
            pane.setStyle("-fx-border-color: "
                    + GameImageLoader.colorHex(tile.occupiedByColor())
                    + "; -fx-border-width: 2;");
        } else {
            pane.setStyle("-fx-border-color: #4a3010; -fx-border-width: 1;");
        }
        pane.setOpacity(tile.free() ? 1.0 : 0.72);

        return pane;
    }

    // ── Totem legend ───────────────────────────────────────────────────────────

    /** Small VBox showing each player's totem image with their nickname. */
    private Node buildTotemLegend(List<PlayerState> players) {
        VBox legend = new VBox(6);
        legend.setAlignment(Pos.TOP_LEFT);
        legend.setStyle("-fx-padding: 4 0 0 8;");
        for (PlayerState ps : players) {
            if (ps.getColor() == null) continue;
            HBox row = new HBox(6);
            row.setAlignment(Pos.CENTER_LEFT);
            URL totemUrl = getClass().getResource(
                    "/images/Totem/totem_" + ps.getColor().toLowerCase() + ".png");
            if (totemUrl != null) {
                ImageView iv = new ImageView(new Image(totemUrl.toExternalForm()));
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
