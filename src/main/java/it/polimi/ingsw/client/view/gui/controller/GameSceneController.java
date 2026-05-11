package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.shared.match.view.CardView;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Controller for the main game scene (FXML-driven).
 *
 * <p>Three pieces stitch this together, following the canonical
 * JavaFX pattern shown in the course material:
 *
 * <ul>
 *   <li><b>Observer</b> — implements {@link ModelListener}, registers
 *       on {@link ClientMatchModel} and is notified every time the
 *       model state changes. The UI never asks the model proactively.</li>
 *
 *   <li><b>Binding</b> — bottom-bar buttons expose their
 *       {@code disableProperty} bound to a {@link BooleanProperty}
 *       that mirrors the model's current interaction state. The UI
 *       cannot be enabled at the wrong moment because the binding
 *       is the single source of truth.</li>
 *
 *   <li><b>Worker thread</b> — every action that delegates to the
 *       {@link ClientMatchController} (which may hit the network)
 *       runs on a dedicated single-thread executor, never on the
 *       JavaFX EDT. Errors from the action come back via
 *       {@code Platform.runLater}.</li>
 * </ul>
 *
 * <p>User actions delegate to {@link ClientMatchController}.
 */
public class GameSceneController implements ModelListener {

    /**
     * Single-thread executor for actions delegated to the
     * {@link ClientMatchController}. Keeps potentially-blocking
     * network calls off the JavaFX EDT. Daemon thread so the JVM
     * can exit cleanly when the window closes.
     */
    private static final ExecutorService ACTION_WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gui-action-worker");
        t.setDaemon(true);
        return t;
    });

    private ClientMatchController matchController;
    private ClientMatchModel matchModel;

    /**
     * True when it is the local player's {@code TURN_ACTION} —
     * {@code endTurnButton.disableProperty()} is bound to its
     * inverse. Updated by {@link #refreshUiFromModel()}.
     */
    private final BooleanProperty myTurnInAction = new SimpleBooleanProperty(false);

    @FXML private Label  playerNameLabel;
    @FXML private Label  foodLabel;
    @FXML private Label  prestigeLabel;
    @FXML private HBox   upperRowBox;
    @FXML private HBox   lowerRowBox;
    @FXML private VBox   opponentsBox;
    @FXML private Button endTurnButton;

    /**
     * FXMLLoader calls this right after {@code @FXML} fields are
     * injected. The bindings established here outlive every
     * model refresh; the controller only needs to update the
     * driving {@link BooleanProperty} when the model changes.
     */
    @FXML
    private void initialize() {
        endTurnButton.disableProperty().bind(myTurnInAction.not());
    }

    public void setDependencies(ClientMatchController controller, ClientMatchModel model) {
        this.matchController = controller;
        if (this.matchModel != null) {
            this.matchModel.removeListener(this);
        }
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

    private void refreshUiFromModel() {
        if (matchModel == null) return;

        // ── Update reactive flags — bindings react automatically ───────────
        String me = matchModel.getNickname();
        String currentActor = matchModel.getCurrentActor();
        boolean myTurn = me != null
                && me.equalsIgnoreCase(currentActor)
                && matchModel.getInteractionState() == ClientMatchModel.InteractionState.TURN_ACTION;
        myTurnInAction.set(myTurn);

        // ── Top bar (plain text, fine to set imperatively) ─────────────────
        playerNameLabel.setText(me == null ? "-" : me);
        foodLabel.setText("Food: " + matchModel.getFood());
        prestigeLabel.setText("Prestige: " + matchModel.getPrestige());

        // ── Card rows: render as Button tiles, disabled when not pickable ──
        Set<String> upperPickableNames = pickableNameSet(matchModel.getUpperPickable());
        Set<String> lowerPickableNames = pickableNameSet(matchModel.getLowerPickable());
        renderCardRow(upperRowBox, matchModel.getUpperDisplay(), upperPickableNames, true);
        renderCardRow(lowerRowBox, matchModel.getLowerDisplay(), lowerPickableNames, false);

        renderOpponents();
    }

    private static Set<String> pickableNameSet(List<CardView> pickables) {
        Set<String> names = new HashSet<>();
        for (CardView c : pickables) names.add(c.name());
        return names;
    }

    /**
     * Renders one row of cards. Each tile is a {@link Button} whose
     * {@code disable} state mirrors whether the card is in the
     * pickable set — only cards the player can actually pick are
     * clickable. Pickability comes from the server-side filter
     * already applied to {@link ClientMatchModel#getUpperPickable()}.
     */
    private void renderCardRow(HBox box, List<CardView> cards, Set<String> pickableNames, boolean fromUpper) {
        box.getChildren().clear();
        int position = 1;
        for (CardView c : cards) {
            Button tile = new Button(c.name());
            boolean pickable = pickableNames.contains(c.name());
            tile.setDisable(!pickable || !myTurnInAction.get());
            tile.setStyle("-fx-background-color: " + (pickable ? "#3c5f41" : "#3c3f41")
                    + "; -fx-text-fill: white; -fx-padding: 12; "
                    + "-fx-border-color: #555; -fx-min-width: 80; -fx-font-weight: bold;");
            tile.setTooltip(new Tooltip(c.prettyFormat()));
            final int positionForLambda = position;
            tile.setOnAction(e -> handlePick(fromUpper, positionForLambda));
            box.getChildren().add(tile);
            position++;
        }
    }

    private void renderOpponents() {
        opponentsBox.getChildren().clear();
        String me = matchModel.getNickname();
        for (PlayerState ps : matchModel.getAllPlayerStates()) {
            if (ps.getNickname().equalsIgnoreCase(me)) continue;
            Label row = new Label(ps.getNickname()
                    + "   food=" + ps.getFood()
                    + "   prestige=" + ps.getPrestige());
            row.setStyle("-fx-text-fill: #dddddd; -fx-padding: 4;");
            opponentsBox.getChildren().add(row);
        }
    }

    /**
     * Submits a pick action to the worker executor. Never blocks
     * the JavaFX EDT, never throws on the EDT.
     */
    private void handlePick(boolean fromUpper, int position) {
        if (matchController == null) {
            showNotConnectedAlert("pickCard");
            return;
        }
        ACTION_WORKER.submit(() -> {
            try {
                matchController.pickCardByPosition(fromUpper, position);
            } catch (Exception ex) {
                Platform.runLater(() -> showError("Pick failed: " + ex.getMessage()));
            }
        });
    }

    @FXML
    private void handleEndTurn() {
        if (matchController == null) {
            showNotConnectedAlert("endTurn");
            return;
        }
        ACTION_WORKER.submit(() -> {
            try {
                matchController.endTurn();
            } catch (Exception ex) {
                Platform.runLater(() -> showError("endTurn failed: " + ex.getMessage()));
            }
        });
    }

    @FXML
    private void handleLeave() {
        try {
            JavaFXApp.showLobbyScene();
        } catch (Exception e) {
            System.err.println("[GUI] showLobbyScene failed: " + e.getMessage());
        }
    }

    private static void showNotConnectedAlert(String action) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Info");
        a.setHeaderText(null);
        a.setContentText("Not connected to the server — " + action + " unavailable.");
        a.showAndWait();
    }

    private static void showError(String message) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle("Error");
        a.setHeaderText(null);
        a.setContentText(message);
        a.showAndWait();
    }
}
