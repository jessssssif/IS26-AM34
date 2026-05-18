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

    CardRowRenderer(BiConsumer<Boolean, Integer> pickHandler) {
        this.pickHandler = pickHandler;
    }

    // ── Public API ─────────────────────────────────────────────────────────────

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

    //ritorna set di tutte le carte prendibili
    static Set<String> pickableNames(List<CardView> list) {
        Set<String> s = new HashSet<>();
        if (list == null) return s;
        for (CardView c : list) if (c != null) s.add(c.name());
        return s;
    }

    // ── Private builders ───────────────────────────────────────────────────────

    //costruire UI per ogni carta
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
            lbl.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 9;"
                       + "-fx-wrap-text: true; -fx-text-alignment: center;");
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
