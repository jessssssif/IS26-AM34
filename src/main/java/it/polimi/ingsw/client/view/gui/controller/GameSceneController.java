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

    /**
     * FXML lifecycle hook. Binds the End Turn / Skip Extra Turn buttons to
     * {@link #myTurnInAction}/{@link #inExtraTurn} (enabled only when this
     * player must act), schedules {@link #setupScrollPanes()} for after the
     * scene graph is attached, loads the two summary-rules images via
     * {@link GameImageLoader#loadSummaryImage(String)}, hides the summary
     * overlay at startup, and wires the summary open/close button handlers.
     */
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

    /**
     * Injection point — call from {@code JavaFXApp.showGameScene}. Swaps the
     * registered {@link ModelListener} from any previous model to {@code
     * model}, (re)creates the three renderer delegates
     * ({@link CardRowRenderer}, {@link OfferTrackRenderer},
     * {@link PlayerPanelRenderer}) bound to {@code model}, registers this
     * controller's notification handler with {@link GameNotificationService}
     * so in-game info/error messages render as banners here, and performs an
     * immediate {@link #refreshUiFromModel()} so a (re-)entered scene reflects
     * the current match state right away.
     *
     * @param controller used to forward pick/totem/turn commands to the server
     * @param model      the match model observed for board/turn/event updates
     */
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


    /**
     * {@link ModelListener} callback: the match model changed (e.g. a card
     * pick, totem placement, turn change, or resilience event was applied).
     * Re-renders on the JavaFX Application Thread via {@code Platform.runLater}.
     */
    @Override
    public void onChanged() {
        Platform.runLater(this::refreshUiFromModel);
    }

    // ── Master refresh ─────────────────────────────────────────────────────────

    /**
     * Re-renders the entire game scene from {@link ClientMatchModel}'s
     * current state. No-op if {@link #matchModel} is {@code null} (not yet
     * connected).
     *
     * <p>Computes, from {@link ClientMatchModel#getInteractionState()} and
     * {@link ClientMatchModel#getCurrentActor()}:
     * <ul>
     *   <li>{@code myTurn}/{@code extra} — whether this player must act in
     *       {@code TURN_ACTION}/{@code EXTRA_TURN_ACTION}, driving
     *       {@link #myTurnInAction}/{@link #inExtraTurn} (and thus the
     *       End Turn / Skip Extra Turn button enablement) and the visibility
     *       of the Skip Extra Turn button;</li>
     *   <li>{@code canPlaceTotem} — whether this player must act in
     *       {@code PLACE_TOTEM}, passed to {@link OfferTrackRenderer} so
     *       offer tiles become clickable.</li>
     * </ul>
     *
     * <p>Updates the status label (colour/style/text via
     * {@link #buildStatusText}), the era/round labels, then delegates board
     * rendering to {@link CardRowRenderer} (upper/lower card rows, pickable
     * only if {@code myTurn || extra}), {@link OfferTrackRenderer} (offer
     * track + totem placement, shown only once player states are known) and
     * {@link PlayerPanelRenderer} (right-side player panels). Finally renders
     * the round-event overlay ({@link #renderEventOverlay()}) and the FA4
     * suspension overlay ({@link #renderSuspensionOverlay}, see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1).
     */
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

    /**
     * Shows or hides {@link #suspensionOverlay} depending on whether
     * {@code state} is {@link ClientMatchModel.InteractionState#SUSPENDED} —
     * the FA4 "all but one player disconnected" pause described in
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1, during which the match
     * is frozen server-side until enough players reconnect. No-op if the
     * overlay node was not injected by FXML.
     *
     * @param state the current {@link ClientMatchModel.InteractionState}
     */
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



    /**
     * Shows or hides the round-end resolution overlay
     * ({@link #eventOverlay}) and populates it from
     * {@link ClientMatchModel#getEventOverlayBlocks()}.
     *
     * <p>The overlay is shown if there are resolved-event blocks to display,
     * or if the model is in
     * {@link ClientMatchModel.InteractionState#WAITING_NEXT_ROUND_ACK}
     * (waiting for this and other players to acknowledge before the next
     * round starts); otherwise it is hidden and the method returns early.
     *
     * <p>Each block is rendered via {@link #buildEventCard}; if the round
     * resolved with no effects, a placeholder label is shown instead. The
     * "Next Round" button ({@link #nextRoundButton}) is disabled once
     * {@link ClientMatchModel#isMyAckSent()} is {@code true}, and
     * {@link #waitingForLabel} lists the nicknames still pending
     * acknowledgement ({@link ClientMatchModel#getPendingNextRoundAcks()}).
     */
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
     * Builds a card-style block for a single resolved event: a thumbnail
     * (resolved by {@code block.title()} via
     * {@link GameImageLoader#eventImageName(String)}, searched across the
     * per-era {@code EventCard_Era_*} image folders), a title with an
     * "EVENT RESOLVED" tag, and one bullet line per entry in
     * {@code block.lines()} (e.g. per-player effect outcomes).
     *
     * @param block the resolved-event data to render
     * @return a styled {@link VBox} ready to be added to {@link #eventOverlayBlocks}
     */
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

    /**
     * "Next Round" button: optimistically disables itself and marks this
     * player's acknowledgement as sent ({@link ClientMatchModel#markMyAckSent()})
     * so the UI updates immediately, then sends {@code NEXT_ROUND_ACK} to the
     * server on a background thread via {@link ClientMatchController#sendNextRoundAck()}.
     * The round actually advances once every connected player has
     * acknowledged (tracked server-side and reflected in
     * {@link ClientMatchModel#getPendingNextRoundAcks()}). No-op if
     * {@link #matchController} is {@code null} (not yet connected).
     */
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


    /**
     * Builds the human-readable text for {@link #statusLabel} from the
     * current {@link ClientMatchModel.InteractionState}, distinguishing
     * between this player ({@code me.equalsIgnoreCase(actor)}) and others:
     * <ul>
     *   <li>{@code WAITING} — generic waiting message, naming {@code actor}
     *       if it's another player;</li>
     *   <li>{@code PLACE_TOTEM} — prompts this player to click a highlighted
     *       tile, or shows who else is placing their totem;</li>
     *   <li>{@code TURN_ACTION} — delegates to {@link #buildTurnActionStatus()}
     *       for this player, or names the current actor otherwise;</li>
     *   <li>{@code EXTRA_TURN_ACTION} — prompts this player for the bonus
     *       UPPER pick, or a generic waiting message otherwise;</li>
     *   <li>{@code SUSPENDED} — the FA4 "waiting for reconnects" message
     *       (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1);</li>
     *   <li>any other state — empty string.</li>
     * </ul>
     *
     * @param state the current interaction state
     * @param me    this player's nickname (may be {@code null} before the match starts)
     * @param actor the nickname of the player whose turn it currently is (may be {@code null})
     * @return the status text to display
     */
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

    /**
     * Click callback passed to {@link CardRowRenderer}: picks the card at
     * {@code position} in the upper or lower row. Dispatches to
     * {@link ClientMatchController#pickExtraCardByPosition} if the model is
     * currently in {@link ClientMatchModel.InteractionState#EXTRA_TURN_ACTION},
     * otherwise to {@link ClientMatchController#pickCardByPosition}. Runs on
     * {@link GuiBackgroundExecutor} so the JavaFX Application Thread is not
     * blocked by the network call; failures are reported via
     * {@link #setStatusError}. If {@link #matchController} is {@code null}
     * (not yet connected), reports immediately without dispatching.
     *
     * @param fromUpper {@code true} for the upper row, {@code false} for the lower row
     * @param position  0-based position of the picked card within its row
     */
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

    /**
     * Click callback passed to {@link OfferTrackRenderer}: places this
     * player's totem on the offer tile at {@code letterOrder} via
     * {@link ClientMatchController#placeTotem(int)}, on
     * {@link GuiBackgroundExecutor}. Failures (including the
     * {@code IllegalArgumentException} thrown for an invalid/non-pickable
     * letter order) are reported via {@link #setStatusError}. If
     * {@link #matchController} is {@code null} (not yet connected), reports
     * immediately without dispatching.
     *
     * @param letterOrder the 0-based offer-track letter order to place the totem on
     */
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

    /**
     * "End Turn" button: ends this player's turn via
     * {@link ClientMatchController#endTurn()} on
     * {@link GuiBackgroundExecutor}; failures reported via
     * {@link #setStatusError}. Enabled only while {@link #myTurnInAction} is
     * {@code true} (see {@link #initialize()}'s button binding).
     */
    @FXML private void handleEndTurn() {
        if (matchController == null) { setStatusError("Not connected."); return; }
        GuiBackgroundExecutor.submit(() -> {
            try { matchController.endTurn(); }
            catch (Exception ex) {
                Platform.runLater(() -> setStatusError("End turn failed: " + ex.getMessage()));
            }
        });
    }

    /**
     * "Skip Extra Turn" button: declines the bonus UPPER pick via
     * {@link ClientMatchController#skipExtraTurn()} on
     * {@link GuiBackgroundExecutor}; failures reported via
     * {@link #setStatusError}. Visible/enabled only while
     * {@link #inExtraTurn} is {@code true} (see {@link #initialize()}'s
     * button binding and {@link #refreshUiFromModel()}).
     */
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

    /**
     * Appends a transient banner to {@link #notificationBox}: styled red for
     * errors, grey otherwise, capped at {@link #MAX_NOTIFICATIONS} (oldest
     * dropped first), and auto-fading out after
     * {@link #NOTIFICATION_LINGER_S}/{@link #NOTIFICATION_FADE_S} seconds.
     * Used for messages routed via {@link GameNotificationService} while this
     * scene is active. No-op if {@link #notificationBox} was not injected.
     *
     * @param message the text to display
     * @param isError {@code true} for error styling (red text)
     */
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
