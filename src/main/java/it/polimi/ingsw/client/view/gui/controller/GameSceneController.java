package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;

import java.net.URL;
import javafx.util.Duration;

import java.util.List;

/**
 * Controller for the main game scene.
 *
 * <p>Rendering is fully delegated to four helper classes:
 * <ul>
 *   <li>{@link GameImageLoader}     — image/icon resolution (static utility)</li>
 *   <li>{@link CardRowRenderer}     — upper/lower card rows</li>
 *   <li>{@link OfferTrackRenderer}  — leaderboard image + offer tiles + totem legend</li>
 *   <li>{@link PlayerPanelRenderer} — right-side player panels</li>
 * </ul>
 * Network calls remain here so the helpers stay free of controller dependencies.
 */
public class GameSceneController implements ModelListener {

    private ClientMatchController matchController;
    private ClientMatchModel matchModel;

    private final BooleanProperty myTurnInAction = new SimpleBooleanProperty(false);
    private final BooleanProperty inExtraTurn    = new SimpleBooleanProperty(false);

    // Renderer delegates — created in setDependencies once the model is available
    private CardRowRenderer     cardRowRenderer;
    private OfferTrackRenderer  offerTrackRenderer;
    private PlayerPanelRenderer playerPanelRenderer;

    @FXML private HBox upperRowBox;
    @FXML private HBox lowerRowBox;
    @FXML private HBox offerTrackRow;
    @FXML private Pane leaderboardPane;
    @FXML private HBox offerTilesBox;
    @FXML private VBox       playerPanelsBox;
    @FXML private VBox       notificationBox;
    @FXML private Button     endTurnButton;
    @FXML private Button     skipExtraButton;
    @FXML private Label      eraLabel;
    @FXML private Label      roundCorrenteLabel;
    @FXML private Label      roundLabel;
    @FXML private Label      statusLabel;

    @FXML private VBox       eventOverlay;
    @FXML private VBox       eventOverlayBlocks;
    @FXML private VBox       suspensionOverlay;
    @FXML private Button     nextRoundButton;
    @FXML private Label      waitingForLabel;

    @FXML private Button     summaryButton;
    @FXML private HBox       summaryOverlay;
    @FXML private ImageView  summary_rules1;
    @FXML private ImageView  summary_rules2;
    @FXML private Button     closeSummaryButton;


    private boolean summaryVisible = false;
    private static final int    TOTAL_ROUNDS      = 10;
    private static final int    MAX_NOTIFICATIONS = 5;
    private static final double NOTIFICATION_LINGER_S = 5.0;
    private static final double NOTIFICATION_FADE_S   = 0.8;

    @FXML
    private void initialize() {
        endTurnButton.disableProperty().bind(myTurnInAction.not());
        skipExtraButton.disableProperty().bind(inExtraTurn.not());
        Platform.runLater(this::setupScrollPanes);

    // SUMMARY RULES
        // Load images for the summary rules
        try {
            summary_rules1.setImage(GameImageLoader.loadSummaryImage("/images/summary_rules1.png"));
            summary_rules2.setImage(GameImageLoader.loadSummaryImage("/images/summary_rules2.png"));
        } catch (Exception e) {
            System.err.println("Errore caricamento immagini: " + e.getMessage());
        }

        // Hides the overlay at startup
        summaryOverlay.setVisible(false);
        summaryOverlay.setManaged(false);

        // Summary button action: closes if open, opens if closed
        summaryButton.setOnAction(e -> {
            if (summaryVisible) {
                closeSummary();
            } else {
                openSummary();
            }
        });

        // Close button (X) action: closes the overlay
        closeSummaryButton.setOnAction(e -> closeSummary());

    }

    /** Late-binds the match controller into an already-shown game scene.
     *  On reconnect the network can be wired after the board is on screen,
     *  so the controller injected at scene creation may still be null. */
    public void setMatchController(ClientMatchController controller) {
        this.matchController = controller;
    }

    public void setDependencies(ClientMatchController controller, ClientMatchModel model) {
        this.matchController = controller;
        if (this.matchModel != null) this.matchModel.removeListener(this);
        this.matchModel = model;
        if (model != null) {
            cardRowRenderer     = new CardRowRenderer(this::handlePick);
            offerTrackRenderer  = new OfferTrackRenderer();
            playerPanelRenderer = new PlayerPanelRenderer(model);
            GameNotificationService.register(
                    (msg, isError) -> Platform.runLater(() -> addNotification(msg, isError)));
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

        myTurnInAction.set(myTurn);
        inExtraTurn.set(extra);
        skipExtraButton.setVisible(extra);
        skipExtraButton.setManaged(extra);

        boolean myAction = myTurn || extra
                           || (me != null && me.equalsIgnoreCase(currentActor)
                               && state == ClientMatchModel.InteractionState.PLACE_TOTEM);
        // Bright green + bold when it's your turn to act, amber italic otherwise.
        String __color  = myAction ? "#44ff88" : "#ffaa44";
        String __weight = myAction ? "bold"   : "normal";
        String __style  = myAction ? "normal" : "italic";
        statusLabel.setStyle("-fx-text-fill: " + __color
                + "; -fx-font-size: 13; -fx-font-weight: " + __weight
                + "; -fx-font-style: " + __style + ";");
        statusLabel.setText(buildStatusText(state, me, currentActor));
        int currentRound = matchModel.getCurrentRound();
        int remaining    = Math.max(0, TOTAL_ROUNDS - currentRound);
        eraLabel.setText(matchModel.getCurrentEraName());
        roundCorrenteLabel.setText(String.valueOf(currentRound));
        roundLabel.setText(String.valueOf(remaining));

        boolean canPick = myTurn || extra;
        cardRowRenderer.renderCardRow(upperRowBox, matchModel.getUpperDisplay(),
                CardRowRenderer.pickableNames(matchModel.getUpperPickable()), true,  canPick);
        cardRowRenderer.renderCardRow(lowerRowBox, matchModel.getLowerDisplay(),
                CardRowRenderer.pickableNames(matchModel.getLowerPickable()), false, canPick);

        List<OfferTileView> tiles = matchModel.getAvailableOfferTiles();
        boolean showTrack = !matchModel.getAllPlayerStates().isEmpty();
        offerTrackRow.setVisible(showTrack);
        offerTrackRow.setManaged(showTrack);
        boolean canPlaceTotem = me != null && me.equalsIgnoreCase(currentActor)
                && state == ClientMatchModel.InteractionState.PLACE_TOTEM;
        if (showTrack) {
            offerTrackRenderer.renderOfferTrack(
                    offerTrackRow, leaderboardPane, offerTilesBox,
                    matchModel.getAllPlayerStates().size(), tiles,
                    matchModel.getAllPlayerStates(),
                    matchModel.getTurnOrder(),
                    canPlaceTotem,
                    this::handlePlaceTotem);
        }

        playerPanelRenderer.renderPlayerPanels(playerPanelsBox, me, currentActor);
        renderEventOverlay();
        renderSuspensionOverlay(state);
    }

    private void renderSuspensionOverlay(ClientMatchModel.InteractionState state) {
        boolean suspended = state == ClientMatchModel.InteractionState.SUSPENDED;
        if (suspensionOverlay != null) {
            suspensionOverlay.setVisible(suspended);
            suspensionOverlay.setManaged(suspended);
        }
    }





    /**
     * Configures a vertical ScrollPane for the player panels container.
     *
     * <p>The method wraps {@code playerPanelsBox} inside a {@link ScrollPane}
     * to allow vertical scrolling when the content exceeds the available height.
     * The horizontal scrollbar is disabled, while the vertical scrollbar is
     * shown only when needed.</p>
     *
     * <p>If {@code playerPanelsBox} already has a parent container,
     * it is replaced with the configured ScrollPane while preserving
     * its original position in the parent's children list.</p>
     */
    private void setupScrollPanes() {

        // Vertical scroll for player panels (sidebar)
        ScrollPane playerScroll = new ScrollPane();
        playerScroll.setContent(playerPanelsBox);
        playerScroll.setFitToWidth(true);
        playerScroll.setPannable(true);
        playerScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        playerScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        playerScroll.setMaxHeight(500);               // regola in base alla tua UI
        if (playerPanelsBox.getParent() != null) {
            Pane parent = (Pane) playerPanelsBox.getParent();
            int idx = parent.getChildren().indexOf(playerPanelsBox);
            parent.getChildren().set(idx, playerScroll);
        }

        // Vertical scroll for round-results overlay
        ScrollPane resultsScroll = new ScrollPane();
        resultsScroll.setContent(eventOverlayBlocks);
        resultsScroll.setFitToWidth(true);
        resultsScroll.setPannable(true);
        resultsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        resultsScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        resultsScroll.setMaxHeight(380);
        resultsScroll.setStyle("-fx-background-color:transparent;-fx-background:transparent;");
        resultsScroll.skinProperty().addListener((obs, oldSkin, newSkin) -> {
            if (newSkin == null) return;
            Node vp = resultsScroll.lookup(".viewport");
            if (vp != null) vp.setStyle("-fx-background-color:transparent;");
        });
        if (eventOverlayBlocks.getParent() != null) {
            Pane parent = (Pane) eventOverlayBlocks.getParent();
            int idx = parent.getChildren().indexOf(eventOverlayBlocks);
            parent.getChildren().set(idx, resultsScroll);
        }
    }



    private void renderEventOverlay() {
        List<ClientMatchModel.EventBlock> blocks = matchModel.getEventOverlayBlocks();
        boolean awaitingAck = matchModel.getInteractionState()
                == ClientMatchModel.InteractionState.WAITING_NEXT_ROUND_ACK;
        if (blocks.isEmpty() && !awaitingAck) {
            eventOverlay.setVisible(false);
            eventOverlay.setManaged(false);
            return;
        }

        // Build overlay content
        eventOverlayBlocks.getChildren().clear();
        if (blocks.isEmpty()) {
            Label placeholder = new Label("Round events resolved without effects");
            placeholder.setStyle("-fx-text-fill: #ffd060; -fx-font-size: 15; -fx-font-weight: bold;");
            eventOverlayBlocks.getChildren().add(placeholder);
        } else {
            for (ClientMatchModel.EventBlock block : blocks) {
                eventOverlayBlocks.getChildren().add(buildEventCard(block));
            }
        }

        boolean acked = matchModel.isMyAckSent();
        nextRoundButton.setDisable(acked);
        List<String> pending = matchModel.getPendingNextRoundAcks();
        waitingForLabel.setText(pending.isEmpty()
                ? "" : "Waiting for: " + String.join(", ", pending));

        eventOverlay.setVisible(true);
        eventOverlay.setManaged(true);
    }

    /**
     * Three-phase card row transition for new rounds:
    /** Builds a card-style block for a single resolved event. */
    private VBox buildEventCard(ClientMatchModel.EventBlock block) {
        VBox card = new VBox(8);
        card.setStyle(
                "-fx-background-color: #3a1005;" +
                "-fx-border-color: #c4921a;" +
                "-fx-border-width: 1;" +
                "-fx-border-radius: 6;" +
                "-fx-background-radius: 6;" +
                "-fx-padding: 10 14;");

        // ── Header: event image + title ──────────────────────────────────────
        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);

        // Try to load the event card image as a small thumbnail
        String imageName = GameImageLoader.eventImageName(block.title());
        ImageView thumb = null;
        for (String era : List.of("I", "II", "III", "X")) {
            URL url = getClass().getResource(
                    "/images/EventCard_Era_" + era + "/" + imageName + ".jpg");
            if (url != null) {
                thumb = new ImageView(GameImageLoader.image(url));
                thumb.setFitHeight(72);
                thumb.setPreserveRatio(true);
                thumb.setStyle("-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.5), 4, 0.2, 0, 2);");
                break;
            }
        }
        if (thumb != null) header.getChildren().add(thumb);

        VBox titleBox = new VBox(2);
        Label tag = new Label("EVENT RESOLVED");
        tag.setStyle("-fx-text-fill: #c4921a; -fx-font-size: 9; -fx-font-weight: bold;");
        Label title = new Label(block.title());
        title.setStyle("-fx-text-fill: #ffd060; -fx-font-size: 15; -fx-font-weight: bold;");
        title.setWrapText(true);
        titleBox.getChildren().addAll(tag, title);
        header.getChildren().add(titleBox);
        card.getChildren().add(header);

        // ── Separator ────────────────────────────────────────────────────────
        Separator sep = new Separator();
        sep.setStyle("-fx-opacity: 0.3;");
        card.getChildren().add(sep);

        // ── Lines ────────────────────────────────────────────────────────────
        VBox linesBox = new VBox(4);
        linesBox.setPadding(new Insets(0, 0, 0, 4));
        for (String line : block.lines()) {
            Label l = new Label("• " + line);
            l.setStyle("-fx-text-fill: #e8d8b0; -fx-font-size: 12;");
            l.setWrapText(true);
            linesBox.getChildren().add(l);
        }
        card.getChildren().add(linesBox);

        return card;
    }

    @FXML
    private void handleNextRound() {
        if (matchController == null) return;
        nextRoundButton.setDisable(true);
        matchModel.markMyAckSent();
        GuiBackgroundExecutor.submit(() -> {
            try {
                matchController.sendNextRoundAck();
            } catch (Exception e) {
                Platform.runLater(() -> setStatusError("Failed to send ack: " + e.getMessage()));
            }
        });
    }

    /** Opens the summary overlay and plays a fade-in animation. */
    private void openSummary() {
        summaryVisible = true;
        summaryOverlay.setVisible(true);
        summaryOverlay.setManaged(true);
        FadeTransition ft = new FadeTransition(Duration.millis(200), summaryOverlay);
        ft.setFromValue(0);
        ft.setToValue(1);
        ft.play();
    }

    /** Closes the summary overlay and plays a fade-out animation.*/
    private void closeSummary() {
        summaryVisible = false;
        FadeTransition ft = new FadeTransition(Duration.millis(150), summaryOverlay);
        ft.setFromValue(1);
        ft.setToValue(0);
        ft.setOnFinished(event -> {
            summaryOverlay.setVisible(false);
            summaryOverlay.setManaged(false);
        });
        ft.play();
    }


    private String buildStatusText(ClientMatchModel.InteractionState state,
                                   String me, String actor) {
        boolean myActor = me != null && me.equalsIgnoreCase(actor);
        return switch (state) {
            case WAITING           -> actor != null && !myActor
                    ? "Waiting for " + actor + "..."
                    : "Waiting...";
            case PLACE_TOTEM       -> myActor
                    ? "▶ It's your turn — click on a GREEN tile to place your totem."
                    : (actor != null ? actor + " is placing totem..." : "Placing totem...");
            case TURN_ACTION       -> myActor
                    ? buildTurnActionStatus()
                    : (actor != null ? "Waiting for " + actor + " to pick..." : "Waiting...");
            case EXTRA_TURN_ACTION -> myActor
                    ? "▶ Extra turn — pick another UPPER card (click one), or press SKIP EXTRA TURN."
                    : "Waiting for extra turn...";
            case SUSPENDED         -> "⚠  Game suspended: waiting for more players to reconnect...";
            default                -> "";
        };
    }

    /** Builds the "Your turn" status with picks-left info, mirroring the CLI prompt. */
    private String buildTurnActionStatus() {
        int up = matchModel.getRemainingUpperPicks();
        int lo = matchModel.getRemainingLowerPicks();
        if (up == 0 && lo == 0) {
            return "▶ Your turn — no picks left. Press END TURN to pass.";
        }
        StringBuilder sb = new StringBuilder("▶ Your turn — click a card to pick: ");
        if (up > 0) sb.append(up).append(" from UPPER");
        if (up > 0 && lo > 0) sb.append(", ");
        if (lo > 0) sb.append(lo).append(" from LOWER (building, optional)");
        sb.append(". Press END TURN when done.");
        return sb.toString();
    }

    // ── Action handlers ────────────────────────────────────────────────────────

    private void handlePick(boolean fromUpper, int position) {
        if (matchController == null) { setStatusError("Not connected."); return; }
        GuiBackgroundExecutor.submit(() -> {
            try {
                if (matchModel.getInteractionState()
                        == ClientMatchModel.InteractionState.EXTRA_TURN_ACTION)
                    matchController.pickExtraCardByPosition(fromUpper, position);
                else
                    matchController.pickCardByPosition(fromUpper, position);
            } catch (Exception ex) {
                Platform.runLater(() -> setStatusError("Pick failed: " + ex.getMessage()));
            }
        });
    }

    private void handlePlaceTotem(int letterOrder) {
        if (matchController == null) { setStatusError("Not connected."); return; }
        GuiBackgroundExecutor.submit(() -> {
            try {
                matchController.placeTotem(letterOrder);
            } catch (Exception ex) {
                Platform.runLater(
                        () -> setStatusError("Totem placement failed: " + ex.getMessage()));
            }
        });
    }

    @FXML private void handleEndTurn() {
        if (matchController == null) { setStatusError("Not connected."); return; }
        GuiBackgroundExecutor.submit(() -> {
            try { matchController.endTurn(); }
            catch (Exception ex) {
                Platform.runLater(() -> setStatusError("End turn failed: " + ex.getMessage()));
            }
        });
    }

    @FXML private void handleSkipExtra() {
        if (matchController == null) { setStatusError("Not connected."); return; }
        GuiBackgroundExecutor.submit(() -> {
            try { matchController.skipExtraTurn(); }
            catch (Exception ex) {
                Platform.runLater(() -> setStatusError("Skip failed: " + ex.getMessage()));
            }
        });
    }

    // ── Notification bar ───────────────────────────────────────────────────────

    private void addNotification(String message, boolean isError) {
        if (notificationBox == null) return;

        Label lbl = new Label(message);
        lbl.setWrapText(true);
        lbl.setMaxWidth(600);
        String __c = isError ? "#ff8888" : "#cccccc";
        lbl.setStyle("-fx-text-fill: " + __c + "; -fx-font-size: 12;");

        notificationBox.getChildren().add(lbl);

        // Keep at most MAX_NOTIFICATIONS entries
        while (notificationBox.getChildren().size() > MAX_NOTIFICATIONS)
            notificationBox.getChildren().remove(0);

        // Auto-fade after NOTIFICATION_LINGER_S seconds
        PauseTransition pause = new PauseTransition(Duration.seconds(NOTIFICATION_LINGER_S));
        pause.setOnFinished(e -> {
            FadeTransition fade = new FadeTransition(Duration.seconds(NOTIFICATION_FADE_S), lbl);
            fade.setFromValue(1.0);
            fade.setToValue(0.0);
            fade.setOnFinished(f -> notificationBox.getChildren().remove(lbl));
            fade.play();
        });
        pause.play();
    }

    /** Sets statusLabel text in error styling (red italic). */
    private void setStatusError(String msg) {
        statusLabel.setStyle("-fx-text-fill: #ff6666; -fx-font-size: 13; -fx-font-style: italic;");
        statusLabel.setText(msg);
    }
}
