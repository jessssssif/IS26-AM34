package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.net.URL;
import java.util.*;

/**
 * Controller for the main game scene.
 *
 * <p>Card images are resolved from extras (meal, discount, endGamePP, stars, icon,
 * playersNumber) because CharacterCard.getNormalName() returns only the type string.
 * Building and Event card names match their filenames directly.
 */
public class GameSceneController implements ModelListener {

    private ClientMatchController matchController;
    private ClientMatchModel matchModel;

    private final BooleanProperty myTurnInAction = new SimpleBooleanProperty(false);
    private final BooleanProperty inExtraTurn    = new SimpleBooleanProperty(false);

    // Card tile dimensions
    private static final double CARD_W = 90;
    private static final double CARD_H = 138;
    // Offer tile dimensions
    private static final double TILE_W = 95;
    private static final double TILE_H = 140;

    @FXML private HBox      upperRowBox;
    @FXML private HBox      lowerRowBox;
    @FXML private HBox      offerTrackRow;
    @FXML private ImageView boardImageView;
    @FXML private HBox      offerTilesBox;
    @FXML private VBox      playerPanelsBox;
    @FXML private Button    endTurnButton;
    @FXML private Button    skipExtraButton;
    @FXML private Label     eraLabel;
    @FXML private Label     roundCorrenteLabel;
    @FXML private Label     roundLabel;
    @FXML private Label     statusLabel;

    @FXML
    private void initialize() {
        endTurnButton.disableProperty().bind(myTurnInAction.not());
        skipExtraButton.disableProperty().bind(inExtraTurn.not());
    }

    public void setDependencies(ClientMatchController controller, ClientMatchModel model) {
        this.matchController = controller;
        if (this.matchModel != null) this.matchModel.removeListener(this);
        this.matchModel = model;
        if (model != null) {
            model.addListener(this);
            refreshUiFromModel();
        }
    }

    @Override
    public void onChanged() {
        Platform.runLater(this::refreshUiFromModel);
    }

    // ── Master refresh ─────────────────────────────────────────────────────────

    private void refreshUiFromModel() {
        if (matchModel == null) return;

        ClientMatchModel.InteractionState state = matchModel.getInteractionState();
        String me          = matchModel.getNickname();
        String currentActor = matchModel.getCurrentActor();

        boolean myTurn = me != null && me.equalsIgnoreCase(currentActor)
                         && state == ClientMatchModel.InteractionState.TURN_ACTION;
        boolean extra  = me != null && me.equalsIgnoreCase(currentActor)
                         && state == ClientMatchModel.InteractionState.EXTRA_TURN_ACTION;
        boolean totem  = me != null && me.equalsIgnoreCase(currentActor)
                         && state == ClientMatchModel.InteractionState.PLACE_TOTEM;

        myTurnInAction.set(myTurn);
        inExtraTurn.set(extra);
        skipExtraButton.setVisible(extra);
        skipExtraButton.setManaged(extra);

        statusLabel.setStyle("-fx-text-fill: #ffaa44; -fx-font-size: 13; -fx-font-style: italic;");
        statusLabel.setText(buildStatusText(state, me, currentActor));
        eraLabel.setText(matchModel.getCurrentEraName());
        roundCorrenteLabel.setText(String.valueOf(matchModel.getCurrentRound()));
        roundLabel.setText("-");

        boolean canPick = myTurn || extra;
        renderCardRow(upperRowBox, matchModel.getUpperDisplay(),
                      pickableNames(matchModel.getUpperPickable()), true,  canPick);
        renderCardRow(lowerRowBox, matchModel.getLowerDisplay(),
                      pickableNames(matchModel.getLowerPickable()), false, canPick);

        List<OfferTileView> tiles = matchModel.getAvailableOfferTiles();
        // Show the track whenever the game is in progress — even if this
        // client hasn't received OFFER_TILES_AVAILABLE yet (non-current
        // players may receive it slightly after the state update that
        // triggers this render).
        boolean showTrack = !matchModel.getAllPlayerStates().isEmpty();
        offerTrackRow.setVisible(showTrack);
        offerTrackRow.setManaged(showTrack);
        if (showTrack) renderOfferTrack(matchModel.getAllPlayerStates().size(), tiles, totem);

        renderPlayerPanels(me, currentActor);
    }

    private String buildStatusText(ClientMatchModel.InteractionState state, String me, String actor) {
        boolean myActor = me != null && me.equalsIgnoreCase(actor);
        return switch (state) {
            case WAITING           -> "Waiting...";
            case PLACE_TOTEM       -> myActor ? "Your turn — place your totem!"
                                              : (actor != null ? actor + " is placing totem..." : "Placing totem...");
            case TURN_ACTION       -> myActor ? "Your turn — pick a card!"
                                              : (actor != null ? actor + "'s turn..." : "Waiting...");
            case EXTRA_TURN_ACTION -> myActor ? "Extra turn — pick a card or skip!"
                                              : "Waiting for extra turn...";
            case SUSPENDED         -> "⚠  Game suspended (player disconnected)";
            default                -> "";
        };
    }

    // ── Card row rendering ─────────────────────────────────────────────────────

    private static Set<String> pickableNames(List<CardView> list) {
        Set<String> s = new HashSet<>();
        for (CardView c : list) s.add(c.name());
        return s;
    }

    private void renderCardRow(HBox box, List<CardView> cards,
                               Set<String> pickable, boolean fromUpper, boolean canPick) {
        box.getChildren().clear();
        // Keep original 1-based positions so pick commands reach the server
        // with the correct index, but display event cards first for clarity.
        record Slot(CardView card, int pos) {}
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < cards.size(); i++) slots.add(new Slot(cards.get(i), i + 1));
        slots.sort((a, b) -> {
            boolean ae = "EVENT".equalsIgnoreCase(a.card().kind());
            boolean be = "EVENT".equalsIgnoreCase(b.card().kind());
            return Boolean.compare(!ae, !be); // events first
        });
        for (Slot s : slots) {
            box.getChildren().add(
                    buildCardTile(s.card(), pickable.contains(s.card().name()) && canPick,
                                  fromUpper, s.pos()));
        }
    }

    private Node buildCardTile(CardView card, boolean clickable, boolean fromUpper, int position) {
        StackPane pane = new StackPane();
        pane.setPrefWidth(CARD_W);
        pane.setPrefHeight(CARD_H);
        pane.setMaxWidth(CARD_W);

        Image img = loadCardImage(card);
        if (img != null) {
            ImageView iv = new ImageView(img);
            iv.setFitWidth(CARD_W);
            iv.setFitHeight(CARD_H);
            iv.setPreserveRatio(false);
            pane.getChildren().add(iv);
        } else {
            // Fallback: dark tile with type name
            VBox fallback = new VBox(4);
            fallback.setAlignment(Pos.CENTER);
            fallback.setPrefSize(CARD_W, CARD_H);
            fallback.setStyle("-fx-background-color: #2e3030;");
            Label lbl = new Label(card.name().replace("_", " "));
            lbl.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 9; -fx-wrap-text: true; -fx-text-alignment: center;");
            lbl.setWrapText(true);
            lbl.setMaxWidth(CARD_W - 8);
            fallback.getChildren().add(lbl);
            pane.getChildren().add(fallback);
        }

        Tooltip.install(pane, new Tooltip(card.prettyFormat()));

        if (clickable) {
            pane.setStyle("-fx-border-color: #4CAF50; -fx-border-width: 3; -fx-cursor: hand;");
            Button overlay = new Button();
            overlay.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            overlay.setStyle("-fx-background-color: rgba(76,175,80,0.15);");
            final int pos = position;
            overlay.setOnAction(e -> handlePick(fromUpper, pos));
            pane.getChildren().add(overlay);
        } else {
            pane.setStyle("-fx-border-color: #1e1e1e; -fx-border-width: 1;");
            pane.setOpacity(0.82);
        }

        return pane;
    }

    // ── Offer track ────────────────────────────────────────────────────────────

    private void renderOfferTrack(int playerCount, List<OfferTileView> tiles, boolean myTotemTurn) {
        int n = Math.max(2, Math.min(5, playerCount));
        URL boardUrl = getClass().getResource("/images/LeadBoard/leadboardFor" + n + "Player.png");
        if (boardUrl != null) {
            boardImageView.setImage(new Image(boardUrl.toExternalForm()));
            boardImageView.setPreserveRatio(true);
            // Fixed size: board is on the left side, tiles scroll to the right
            boardImageView.setFitWidth(200);
            boardImageView.setFitHeight(155);
        }

        offerTilesBox.getChildren().clear();
        offerTilesBox.setAlignment(Pos.CENTER_LEFT);
        for (OfferTileView tile : tiles) {
            offerTilesBox.getChildren().add(buildOfferTile(tile, myTotemTurn));
        }

        // Totem color legend injected as second child of offerTrackRow
        // (index 0 = inner HBox with board+tiles, index 1 = legend)
        if (offerTrackRow.getChildren().size() > 1)
            offerTrackRow.getChildren().remove(1);
        offerTrackRow.getChildren().add(buildTotemLegend());
    }

    private Node buildOfferTile(OfferTileView tile, boolean clickable) {
        StackPane pane = new StackPane();
        pane.setPrefSize(TILE_W, TILE_H);
        pane.setMaxSize(TILE_W, TILE_H);

        // Offer card background image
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

        // Totem overlay if occupied — placed in the white box at the top of the offer card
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

        // Letter label at bottom
        Label letter = new Label(tile.letterLabel());
        letter.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 12;"
                + "-fx-background-color: rgba(0,0,0,0.6); -fx-padding: 2 6;");
        StackPane.setAlignment(letter, Pos.BOTTOM_CENTER);
        pane.getChildren().add(letter);

        // Pick info tooltip
        String tt = tile.letterLabel()
                + "  ↑" + tile.picksFromUpper() + "  ↓" + tile.picksFromLower()
                + (tile.foodAction() != 0 ? "  +food:" + tile.foodAction() : "")
                + (tile.free() ? "  [FREE]" : "  [" + tile.occupiedByColor() + "]");
        Tooltip.install(pane, new Tooltip(tt));

        // Clickable during my PLACE_TOTEM turn
        if (clickable && tile.free()) {
            pane.setStyle("-fx-border-color: #d4a820; -fx-border-width: 3; -fx-cursor: hand;");
            Button overlay = new Button();
            overlay.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            overlay.setStyle("-fx-background-color: rgba(212,168,32,0.22);");
            final int order = tile.letterOrder();
            overlay.setOnAction(e -> handlePlaceTotem(order));
            pane.getChildren().add(overlay);

            // "▼ place" hint label
            Label hint = new Label("▼ place");
            hint.setStyle("-fx-text-fill: #d4a820; -fx-font-size: 10; -fx-font-weight: bold;"
                    + "-fx-background-color: rgba(0,0,0,0.55); -fx-padding: 2 5;");
            StackPane.setAlignment(hint, Pos.TOP_CENTER);
            pane.getChildren().add(hint);
        } else if (!tile.free()) {
            pane.setStyle("-fx-border-color: " + colorHex(tile.occupiedByColor())
                    + "; -fx-border-width: 2;");
        } else {
            pane.setStyle("-fx-border-color: #4a3010; -fx-border-width: 1;");
        }

        return pane;
    }

    /** Small VBox showing each player's color totem with their nickname. */
    private Node buildTotemLegend() {
        VBox legend = new VBox(6);
        legend.setAlignment(Pos.TOP_LEFT);
        legend.setStyle("-fx-padding: 4 0 0 8;");
        for (PlayerState ps : matchModel.getAllPlayerStates()) {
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

    // ── Player panels ──────────────────────────────────────────────────────────

    private void renderPlayerPanels(String me, String currentActor) {
        playerPanelsBox.getChildren().clear();
        List<PlayerState> players = new ArrayList<>(matchModel.getAllPlayerStates());
        players.sort((a, b) -> {
            if (a.getNickname().equalsIgnoreCase(me)) return -1;
            if (b.getNickname().equalsIgnoreCase(me)) return 1;
            return 0;
        });
        for (PlayerState ps : players)
            playerPanelsBox.getChildren().add(buildPlayerPanel(ps, me, currentActor));
    }

    private Node buildPlayerPanel(PlayerState ps, String me, String currentActor) {
        boolean isSelf  = ps.getNickname().equalsIgnoreCase(me);
        boolean isActor = ps.getNickname().equalsIgnoreCase(currentActor);
        boolean offline = matchModel.getDisconnectedPlayers().contains(ps.getNickname());

        VBox panel = new VBox(6);
        panel.setStyle(
                "-fx-background-color: " + (isSelf ? "#3a150a" : "#2a1008") + ";"
                + "-fx-padding: 8 10;"
                + "-fx-border-color: " + (isActor ? "#d4a820" : "#4a2010") + ";"
                + "-fx-border-width: 2;"
                + "-fx-border-radius: 3;");

        // Header: name + prestige badge
        HBox header = new HBox(6);
        header.setAlignment(Pos.CENTER_LEFT);
        Label nameL = new Label(ps.getNickname() + (isSelf ? " (YOU)" : "") + (offline ? " ⚡" : ""));
        nameL.setStyle("-fx-text-fill: " + (offline ? "#777" : "#ffffff")
                + "; -fx-font-weight: bold; -fx-font-size: 12;");
        HBox.setHgrow(nameL, Priority.ALWAYS);

        HBox badge = new HBox(3);
        badge.setAlignment(Pos.CENTER);
        badge.setStyle("-fx-background-color: #1a3a7a; -fx-padding: 3 7; -fx-background-radius: 4;");
        ImageView starIv = loadIcon("icon_star.png", 13);
        if (starIv != null) badge.getChildren().add(starIv);
        Label prestL = new Label(String.valueOf(ps.getPrestige()));
        prestL.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 11;");
        badge.getChildren().add(prestL);

        // Totem mini image in badge
        String color = ps.getColor();
        if (color != null) {
            URL totemUrl = getClass().getResource(
                    "/images/Totem/totem_" + color.toLowerCase() + ".png");
            if (totemUrl != null) {
                ImageView totemIv = new ImageView(new Image(totemUrl.toExternalForm()));
                totemIv.setFitHeight(22);
                totemIv.setPreserveRatio(true);
                badge.getChildren().add(0, totemIv);
            }
        }

        header.getChildren().addAll(nameL, badge);
        panel.getChildren().add(header);

        // Stats grid: food | 🏹HUNTER | ARTIST / CONSTRUCTOR | SHAMAN | INVENTOR / PICKER
        Map<String, Integer> cc = countCharacterTypes(ps);
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(5);
        addIconStat(grid,  "icon_food.png",     ps.getFood(),                      0, 0);
        addTextStat(grid,  "🏹",               cc.getOrDefault("HUNTER",  0),     0, 1);
        addIconStat(grid,  "icon_artist.png",   cc.getOrDefault("ARTIST",  0),     0, 2);
        addIconStat(grid,  "icon_builder.png",  cc.getOrDefault("CONSTRUCTOR", 0), 1, 0);
        addIconStat(grid,  "icon_shaman.png",   cc.getOrDefault("SHAMAN",  0),     1, 1);
        addIconStat(grid,  "icon_inventor.png", cc.getOrDefault("INVENTOR", 0),    1, 2);
        addIconStat(grid,  "icon_gatherer.png", cc.getOrDefault("PICKER",  0),     2, 0);
        panel.getChildren().add(grid);
        return panel;
    }

    private void addIconStat(GridPane grid, String iconFile, int value, int row, int col) {
        HBox cell = new HBox(3);
        cell.setAlignment(Pos.CENTER_LEFT);
        ImageView iv = loadIcon(iconFile, 16);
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

    // ── Image loading ──────────────────────────────────────────────────────────

    private Image loadCardImage(CardView card) {
        if (card == null) return null;
        String folder = kindToFolder(card.kind()) + "_Era_" + card.era();
        String baseName = buildImageBaseName(card);

        // Try base name then variant suffixes (_2, _3, _4, _5)
        for (String suffix : new String[]{"", "_2", "_3", "_4", "_5"}) {
            for (String ext : new String[]{".jpg", ".Jpg", ".JPG"}) {
                URL url = getClass().getResource("/images/" + folder + "/" + baseName + suffix + ext);
                if (url != null) return new Image(url.toExternalForm());
            }
        }
        return null;
    }

    /**
     * Reconstructs the image filename stem from CardView data.
     *
     * <p>CHARACTER cards encode parameters in the filename (e.g. HUNTER_MEAL_PLAYER2).
     * BUILDING and EVENT cards use CamelCase filenames that don't match their
     * SNAKE_CASE enum names, and some have typos in the actual image files.
     */
    private static String buildImageBaseName(CardView card) {
        Map<String, String> extras = card.extras() != null ? card.extras() : Map.of();
        String kind = card.kind() != null ? card.kind().toUpperCase() : "CHARACTER";

        if ("BUILDING".equals(kind)) return buildingImageName(card.name(), extras);
        if ("EVENT".equals(kind))    return eventImageName(card.name());

        // CHARACTER
        String n = extras.getOrDefault("playersNumber", "2");
        return switch (card.name().toUpperCase()) {
            case "HUNTER" -> {
                String meal = "true".equalsIgnoreCase(extras.get("meal")) ? "MEAL" : "NOMEAL";
                yield "HUNTER_" + meal + "_PLAYER" + n;
            }
            case "CONSTRUCTOR" -> {
                String d  = extras.getOrDefault("discount",   "1");
                String pp = extras.getOrDefault("endGamePP",  "0");
                yield "CONSTRUCTOR_DISCOUNT" + d + "_PP" + pp + "_PLAYER" + n;
            }
            case "ARTIST"  -> "ARTIST_PLAYER"  + n;
            case "PICKER"  -> "PICKER_PLAYER"   + n;
            case "SHAMAN"  -> {
                String stars = extras.getOrDefault("stars", "1");
                yield "SHAMAN_" + stars + "_PLAYER" + n;
            }
            case "INVENTOR" -> {
                String icon = extras.getOrDefault("icon", "BOWL").toUpperCase();
                yield "INVENTOR_" + icon + "_PLAYER" + n;
            }
            default -> card.name() + "_PLAYER" + n;
        };
    }

    /** BuildingName enum (SNAKE_CASE) → actual CamelCase filename stem. */
    private static String buildingImageName(String enumName, Map<String, String> extras) {
        String targetType = extras.getOrDefault("targetType", "").toUpperCase();
        return switch (enumName.toUpperCase()) {
            case "TOTEM_BONUS"       -> "TotemBonus";
            case "INVENTOR_PAIR"     -> "InvertorPair";          // typo in image filename
            case "SET6CHARACTER"     -> "Set6Characters";
            case "HUNT_BOOST"        -> "HuntBoost";
            case "PAINTING_BOOST"    -> "PaintingBoost";
            case "RITUAL_BOOST"      -> "RitualBoost";
            case "RITUAL_SHIELD"     -> "RitualShield";
            case "ENDING6CHARACTER"  -> "Ending6Character";
            case "ENDING_BOOST"      -> "EndingBoost";
            case "EXTRA_TURN"        -> "ExtraTurn";
            case "SET_ENDING_POINTS" -> "SetEndingPoints";
            case "SHAMAN_DOMINANCE"  -> "ShamanDominance";
            case "DISCOUNT_SUSTENTANCE" -> switch (targetType) {
                // "DiscoutSustentance" is a typo in the actual Picker filename
                case "PICKER"   -> "DiscoutSustentanceForPicker";
                case "INVENTOR" -> "DiscountSustenanceForInventor";
                default         -> "DiscountSustenanceForArtist";
            };
            case "ENDING_CHARACTERS" -> switch (targetType) {
                case "BUILDER"  -> "EndingCharactersForBuilder";
                case "HUNTER"   -> "EndingCharactersForHunter";
                case "INVENTOR" -> "EndingCharactersForInventor";
                case "PAINTER"  -> "EndingCharactersForPainter";
                case "PICKER"   -> "EndingCharactersForPicker";
                case "SHAMAN"   -> "EndingCharactersForShaman";
                default         -> "EndingCharactersForHunter";
            };
            default -> enumName;
        };
    }

    /** EventCardType enum (SNAKE_CASE) → actual CamelCase filename stem. */
    private static String eventImageName(String enumName) {
        return switch (enumName.toUpperCase()) {
            case "HUNT"      -> "Hunt";
            case "RITUAL"    -> "Ritual";
            case "PAINTINGS" -> "Paintings";
            case "SUSTENANCE" -> "Sustentance";  // typo in image filename
            default          -> enumName;
        };
    }

    private ImageView loadIcon(String filename, double size) {
        URL url = getClass().getResource("/images/Character_Icon/" + filename);
        if (url == null) url = getClass().getResource("/images/" + filename);
        if (url == null) return null;
        ImageView iv = new ImageView(new Image(url.toExternalForm()));
        iv.setFitHeight(size);
        iv.setPreserveRatio(true);
        return iv;
    }

    private static String kindToFolder(String kind) {
        if (kind == null) return "CharacterCard";
        return switch (kind.toUpperCase()) {
            case "BUILDING" -> "BuildingCard";
            case "EVENT"    -> "EventCard";
            default         -> "CharacterCard";
        };
    }

    /** Maps a color name string to a CSS hex for border highlights. */
    private static String colorHex(String color) {
        if (color == null) return "#888888";
        return switch (color.toUpperCase()) {
            case "RED"    -> "#e53935";
            case "BLUE"   -> "#1e88e5";
            case "BLACK"  -> "#616161";
            case "YELLOW" -> "#f9a825";
            case "WHITE"  -> "#e0e0e0";
            default       -> "#888888";
        };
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

    // ── Action handlers ────────────────────────────────────────────────────────

    private void handlePick(boolean fromUpper, int position) {
        if (matchController == null) { setStatus("Not connected.", true); return; }
        GuiBackgroundExecutor.submit(() -> {
            try {
                if (matchModel.getInteractionState() == ClientMatchModel.InteractionState.EXTRA_TURN_ACTION)
                    matchController.pickExtraCardByPosition(fromUpper, position);
                else
                    matchController.pickCardByPosition(fromUpper, position);
            } catch (Exception ex) {
                Platform.runLater(() -> setStatus("Pick failed: " + ex.getMessage(), true));
            }
        });
    }

    private void handlePlaceTotem(int letterOrder) {
        if (matchController == null) { setStatus("Not connected.", true); return; }
        GuiBackgroundExecutor.submit(() -> {
            try {
                matchController.placeTotem(letterOrder);
            } catch (Exception ex) {
                Platform.runLater(() -> setStatus("Totem placement failed: " + ex.getMessage(), true));
            }
        });
    }

    @FXML private void handleEndTurn() {
        if (matchController == null) { setStatus("Not connected.", true); return; }
        GuiBackgroundExecutor.submit(() -> {
            try { matchController.endTurn(); }
            catch (Exception ex) { Platform.runLater(() -> setStatus("End turn failed: " + ex.getMessage(), true)); }
        });
    }

    @FXML private void handleSkipExtra() {
        if (matchController == null) { setStatus("Not connected.", true); return; }
        GuiBackgroundExecutor.submit(() -> {
            try { matchController.skipExtraTurn(); }
            catch (Exception ex) { Platform.runLater(() -> setStatus("Skip failed: " + ex.getMessage(), true)); }
        });
    }

    @FXML private void handleLeave() {
        try { JavaFXApp.showLobbyScene(); }
        catch (Exception e) { System.err.println("[GUI] showLobbyScene failed: " + e.getMessage()); }
    }

    /** Sets statusLabel text. isError=true → red; false → normal amber italic. */
    private void setStatus(String msg, boolean isError) {
        statusLabel.setStyle(isError
                ? "-fx-text-fill: #ff6666; -fx-font-size: 13; -fx-font-style: italic;"
                : "-fx-text-fill: #ffaa44; -fx-font-size: 13; -fx-font-style: italic;");
        statusLabel.setText(msg);
    }
}
