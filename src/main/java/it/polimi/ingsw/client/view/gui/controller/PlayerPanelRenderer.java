package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.shared.match.view.CardView;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.net.URL;
import java.util.*;

/**
 * Renders the right-side player panels (name, prestige badge, stats grid).
 * Reads player state directly from the model reference; no network calls.
 */
class PlayerPanelRenderer {

    private final ClientMatchModel model;

    PlayerPanelRenderer(ClientMatchModel model) {
        this.model = model;
    }

    // ── Public API ─────────────────────────────────────────────────────────────

    void renderPlayerPanels(VBox playerPanelsBox, String me, String currentActor) {
        playerPanelsBox.getChildren().clear();
        List<PlayerState> players = new ArrayList<>(model.getAllPlayerStates());
        // Show the local player first
        players.sort((a, b) -> {
            if (a.getNickname().equalsIgnoreCase(me)) return -1;
            if (b.getNickname().equalsIgnoreCase(me)) return 1;
            return 0;
        });
        for (PlayerState ps : players)
            playerPanelsBox.getChildren().add(buildPlayerPanel(ps, me, currentActor));
    }

    // ── Private builders ───────────────────────────────────────────────────────

    private Node buildPlayerPanel(PlayerState ps, String me, String currentActor) {
        boolean isSelf  = ps.getNickname().equalsIgnoreCase(me);
        boolean isActor = ps.getNickname().equalsIgnoreCase(currentActor);
        boolean offline = model.getDisconnectedPlayers().contains(ps.getNickname());

        VBox panel = new VBox(6);
        panel.setStyle(
                "-fx-background-color: " + (isSelf ? "#3a150a" : "#2a1008") + ";"
                + "-fx-padding: 8 10;"
                + "-fx-border-color: " + (isActor ? "#d4a820" : "#4a2010") + ";"
                + "-fx-border-width: 2;"
                + "-fx-border-radius: 3;");

        panel.getChildren().add(buildHeader(ps, isSelf, isActor, offline));
        panel.getChildren().add(buildStatsGrid(ps));
        return panel;
    }

    private HBox buildHeader(PlayerState ps, boolean isSelf,
                             boolean isActor, boolean offline) {
        HBox header = new HBox(6);
        header.setAlignment(Pos.CENTER_LEFT);

        Label nameL = new Label(
                ps.getNickname() + (isSelf ? " (YOU)" : "") + (offline ? " ⚡" : ""));
        nameL.setStyle("-fx-text-fill: " + (offline ? "#777" : "#ffffff")
                + "; -fx-font-weight: bold; -fx-font-size: 12;");
        HBox.setHgrow(nameL, Priority.ALWAYS);

        HBox badge = buildPrestigeBadge(ps);
        header.getChildren().addAll(nameL, badge);
        return header;
    }

    private HBox buildPrestigeBadge(PlayerState ps) {
        HBox badge = new HBox(3);
        badge.setAlignment(Pos.CENTER);
        badge.setStyle("-fx-background-color: #1a3a7a; -fx-padding: 3 7;"
                     + "-fx-background-radius: 4;");

        // Totem mini image
        String color = ps.getColor();
        if (color != null) {
            URL totemUrl = getClass().getResource(
                    "/images/Totem/totem_" + color.toLowerCase() + ".png");
            if (totemUrl != null) {
                ImageView totemIv = new ImageView(new Image(totemUrl.toExternalForm()));
                totemIv.setFitHeight(22);
                totemIv.setPreserveRatio(true);
                badge.getChildren().add(totemIv);
            }
        }

        ImageView starIv = GameImageLoader.loadIcon("icon_star.png", 13);
        if (starIv != null) badge.getChildren().add(starIv);

        Label prestL = new Label(String.valueOf(ps.getPrestige()));
        prestL.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 11;");
        badge.getChildren().add(prestL);
        return badge;
    }

    /** Stats grid: food | 🏹HUNTER | ARTIST / CONSTRUCTOR | SHAMAN | INVENTOR / PICKER */
    private GridPane buildStatsGrid(PlayerState ps) {
        Map<String, Integer> cc = countCharacterTypes(ps);
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(5);
        addIconStat(grid, "icon_food.png",     ps.getFood(),                      0, 0);
        addTextStat(grid, "🏹",               cc.getOrDefault("HUNTER",      0), 0, 1);
        addIconStat(grid, "icon_artist.png",   cc.getOrDefault("ARTIST",      0), 0, 2);
        addIconStat(grid, "icon_builder.png",  cc.getOrDefault("CONSTRUCTOR", 0), 1, 0);
        addIconStat(grid, "icon_shaman.png",   cc.getOrDefault("SHAMAN",      0), 1, 1);
        addIconStat(grid, "icon_inventor.png", cc.getOrDefault("INVENTOR",    0), 1, 2);
        addIconStat(grid, "icon_gatherer.png", cc.getOrDefault("PICKER",      0), 2, 0);
        return grid;
    }

    private void addIconStat(GridPane grid, String iconFile, int value, int row, int col) {
        HBox cell = new HBox(3);
        cell.setAlignment(Pos.CENTER_LEFT);
        ImageView iv = GameImageLoader.loadIcon(iconFile, 16);
        if (iv != null) cell.getChildren().add(iv);
        Label val = new Label(String.valueOf(value));
        val.setStyle("-fx-text-fill: #dddddd; -fx-font-size: 12; -fx-font-weight: bold;");
        cell.getChildren().add(val);
        grid.add(cell, col, row);
    }

    private void addTextStat(GridPane grid, String symbol, int value, int row, int col) {
        HBox cell = new HBox(3);
        cell.setAlignment(Pos.CENTER_LEFT);
        Label sym = new Label(symbol);
        sym.setStyle("-fx-font-size: 13;");
        Label val = new Label(String.valueOf(value));
        val.setStyle("-fx-text-fill: #dddddd; -fx-font-size: 12; -fx-font-weight: bold;");
        cell.getChildren().addAll(sym, val);
        grid.add(cell, col, row);
    }

    private static Map<String, Integer> countCharacterTypes(PlayerState ps) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String t : List.of("HUNTER", "PICKER", "ARTIST", "CONSTRUCTOR", "SHAMAN", "INVENTOR"))
            counts.put(t, 0);
        for (CardView c : ps.getCollectedCards()) {
            if (!"CHARACTER".equalsIgnoreCase(c.kind())) continue;
            String name = c.name().toUpperCase();
            for (String t : counts.keySet()) {
                if (name.startsWith(t)) { counts.merge(t, 1, Integer::sum); break; }
            }
        }
        return counts;
    }
}
