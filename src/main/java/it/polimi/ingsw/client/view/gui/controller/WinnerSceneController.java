package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.JavaFXApp;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.Comparator;
import java.util.List;

/**
 * Controller for the end-game / winner scene (FXML-driven).
 *
 * <p>Receives the final scores from the {@link ClientMatchModel} once
 * the model reaches the GAME_ENDED state. The view is read-only: no
 * actions other than "Back to Lobby".
 */
public class WinnerSceneController {

    @FXML private Label winnerLabel;
    @FXML private VBox leaderboardBox;

    /** Called from JavaFXApp.showWinnerScene with the match model. */
    public void setModel(ClientMatchModel model) {
        if (model == null) return;
        List<EndGameScoreView> scores = model.getFinalScores().stream()
                .sorted(Comparator.comparingInt(EndGameScoreView::prestige).reversed()
                        .thenComparingInt(EndGameScoreView::food).reversed())
                .toList();
        if (!scores.isEmpty()) {
            EndGameScoreView top = scores.get(0);
            winnerLabel.setText("Winner: " + top.nickname()
                    + "  (prestige=" + top.prestige() + ", food=" + top.food() + ")");
        }
        leaderboardBox.getChildren().clear();
        int rank = 1;
        for (EndGameScoreView s : scores) {
            Label row = new Label(rank++ + ".  " + s.nickname()
                    + "   prestige=" + s.prestige()
                    + "   food=" + s.food());
            row.setStyle("-fx-text-fill: #dddddd; -fx-font-size: 16;");
            leaderboardBox.getChildren().add(row);
        }
    }

    @FXML
    private void handleBack() {
        try {
            JavaFXApp.showLobbyScene();
        } catch (Exception e) {
            System.err.println("[GUI] showLobbyScene failed: " + e.getMessage());
        }
    }
}
