package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.JavaFXApp;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.shared.match.view.CardView;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Controller for the main game scene (FXML-driven).
 *
 * <p>Subscribes to {@link ClientMatchModel} as a {@link ModelListener};
 * top-bar resources, card rows, and opponent panel re-render whenever
 * the model changes. The UI never asks the model proactively.
 *
 * <p>User actions delegate to {@link ClientMatchController}.
 */
public class GameSceneController implements ModelListener {

    private ClientMatchController matchController;
    private ClientMatchModel matchModel;

    @FXML private Label playerNameLabel;
    @FXML private Label foodLabel;
    @FXML private Label prestigeLabel;
    @FXML private HBox upperRowBox;
    @FXML private HBox lowerRowBox;
    @FXML private VBox opponentsBox;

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
        playerNameLabel.setText(matchModel.getNickname());
        foodLabel.setText("Food: " + matchModel.getFood());
        prestigeLabel.setText("Prestige: " + matchModel.getPrestige());
        renderCardRow(upperRowBox, matchModel.getUpperDisplay());
        renderCardRow(lowerRowBox, matchModel.getLowerDisplay());
        renderOpponents();
    }

    private void renderCardRow(HBox box, List<CardView> cards) {
        box.getChildren().clear();
        for (CardView c : cards) {
            Label tile = new Label(c.name());
            tile.setStyle("-fx-background-color: #3c3f41; -fx-text-fill: white; "
                    + "-fx-padding: 12; -fx-border-color: #555; -fx-min-width: 80;");
            box.getChildren().add(tile);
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

    @FXML
    private void handleEndTurn() {
        if (matchController == null) {
            Alert a = new Alert(Alert.AlertType.INFORMATION);
            a.setTitle("Mock");
            a.setHeaderText(null);
            a.setContentText("Mock mode — endTurn not wired.");
            a.showAndWait();
            return;
        }
        try {
            matchController.endTurn();
        } catch (Exception e) {
            System.err.println("[GUI] endTurn failed: " + e.getMessage());
        }
    }

    @FXML
    private void handleLeave() {
        try {
            JavaFXApp.showLobbyScene();
        } catch (Exception e) {
            System.err.println("[GUI] showLobbyScene failed: " + e.getMessage());
        }
    }
}
