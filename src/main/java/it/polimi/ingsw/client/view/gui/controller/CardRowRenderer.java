package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.shared.match.view.CardView;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Renders the upper and lower card rows in the game scene.
 *
 * <p>Card tiles are built here; click events are delegated back to
 * {@link GameSceneController} via the {@code pickHandler} callback
 * so that network calls stay in the controller.
 */
class CardRowRenderer {

    static final double CARD_W = 90;
    static final double CARD_H = 138;

    /** Called with (fromUpper, 1-based position) when the player clicks a card. */
    private final BiConsumer<Boolean, Integer> pickHandler;

    /**
     * @param pickHandler invoked with {@code (fromUpper, 1-based position)}
     *                     when the player clicks a pickable card; delegates
     *                     back to {@link GameSceneController#handlePick}
     */
    CardRowRenderer(BiConsumer<Boolean, Integer> pickHandler) {
        this.pickHandler = pickHandler;
    }

    // ── Public API ─────────────────────────────────────────────────────────────

    /**
     * Clears and repopulates {@code box} with one tile per non-null entry of
     * {@code cards}, EVENT-kind cards sorted first. Each tile is built via
     * {@link #buildCardTile} and is clickable only if its
     * {@link CardView#name()} is in {@code pickable} AND {@code canPick} is
     * {@code true}. No-op if {@code cards} is {@code null}.
     *
     * @param box       the row container to populate (upper or lower row)
     * @param cards     every card currently displayed in this row (events and
     *                  unaffordable cards included), may contain {@code null}
     *                  placeholders for empty slots
     * @param pickable  names of cards this player may legally pick from this
     *                  row right now (see {@link #pickableNames}); never {@code null}
     * @param fromUpper {@code true} if {@code box} is the upper row, {@code false} for the lower row
     * @param canPick   {@code true} if it is currently this player's turn to pick
     *                  (otherwise every tile is rendered non-interactive/dimmed)
     */
    void renderCardRow(HBox box, List<CardView> cards,
                       Set<String> pickable, boolean fromUpper, boolean canPick) {

        //pulisce la fila superiore
        box.getChildren().clear();
        if (cards == null) return;
        if (pickable == null) pickable = java.util.Set.of();

        //record di (carta posizione iniziale)
        record Slot(CardView card, int pos) {}
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < cards.size(); i++) {
            CardView c = cards.get(i);
            if (c != null) slots.add(new Slot(c, i + 1));
        }

        // events first
        slots.sort((a, b) -> {
            boolean ae = "EVENT".equalsIgnoreCase(a.card().kind());
            boolean be = "EVENT".equalsIgnoreCase(b.card().kind());
            return Boolean.compare(!ae, !be);

        });

        //chiama metodo buildCardTile per costruire UI per ogni carta e mette nel box
        for (Slot s : slots) {
            box.getChildren().add(
                    buildCardTile(s.card(),
                                  pickable.contains(s.card().name()) && canPick,
                                  fromUpper, s.pos()));
        }
    }

    /**
     * Extracts the {@link CardView#name()} of every non-null entry of
     * {@code list} into a {@link Set}, for use as the {@code pickable}
     * argument of {@link #renderCardRow}.
     *
     * @param list a model-provided list of legally-pickable cards (e.g.
     *             {@code ClientMatchModel#getUpperPickable()}), or {@code null}
     * @return the set of pickable card names; empty (never {@code null}) if
     *         {@code list} is {@code null}
     */
    static Set<String> pickableNames(List<CardView> list) {
        Set<String> s = new HashSet<>();
        if (list == null) return s;
        for (CardView c : list) if (c != null) s.add(c.name());
        return s;
    }

    // ── Private builders ───────────────────────────────────────────────────────

    /**
     * Builds a single card tile: the card image (via
     * {@link GameImageLoader#loadCardImage}, falling back to a dark
     * placeholder with the card's name if no image is found), a tooltip with
     * {@link CardView#prettyFormat()}, and a hover zoom animation.
     *
     * <p>If {@code clickable}, overlays a transparent green-tinted button
     * that, when clicked, invokes {@code pickHandler.accept(fromUpper, position)};
     * otherwise the tile is dimmed to 50% opacity with a plain border.
     *
     * @param card      the card to render
     * @param clickable whether this tile should respond to clicks (i.e. it
     *                  is in the {@code pickable} set and it's this player's turn)
     * @param fromUpper {@code true} if this tile belongs to the upper row
     * @param position  1-based position of this card within its row, passed
     *                  to {@code pickHandler} on click
     * @return the assembled tile node
     */
    private Node buildCardTile(CardView card, boolean clickable,
                               boolean fromUpper, int position) {

        StackPane pane = new StackPane();
        pane.setPrefWidth(CARD_W);
        pane.setPrefHeight(CARD_H);
        pane.setMaxWidth(CARD_W);

        //trova le risorse grafiche corrispondenti
        Image img = GameImageLoader.loadCardImage(card);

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
            lbl.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 9;" + "-fx-wrap-text: true; -fx-text-alignment: center;");
            lbl.setWrapText(true);
            lbl.setMaxWidth(CARD_W - 8);
            fallback.getChildren().add(lbl);
            pane.getChildren().add(fallback);
        }

        //mouse
        Tooltip.install(pane, new Tooltip(card.prettyFormat()));

        if (clickable) {

            pane.setStyle("-fx-border-color: #4CAF50; -fx-border-width: 2; -fx-cursor: hand;");
            Button overlay = new Button();
            overlay.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            overlay.setStyle("-fx-background-color: rgba(76,175,80,0.15);");
            final int pos = position;
            overlay.setOnAction(e -> pickHandler.accept(fromUpper, pos));
            pane.getChildren().add(overlay);

        } else {
            pane.setStyle("-fx-border-color: #1e1e1e; -fx-border-width: 1;");
            pane.setOpacity(0.50);
        }

        // Hover zoom: scale to 110% on enter, back to 100% on exit
        pane.setOnMouseEntered(e -> {
            ScaleTransition st = new ScaleTransition(Duration.millis(120), pane);
            st.setToX(1.20);
            st.setToY(1.20);
            st.play();
        });
        pane.setOnMouseExited(e -> {
            ScaleTransition st = new ScaleTransition(Duration.millis(120), pane);
            st.setToX(1.0);
            st.setToY(1.0);
            st.play();
        });

        return pane;
    }
}
