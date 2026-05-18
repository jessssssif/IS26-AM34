package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Controller for the end-game / winner scene (FXML-driven).
 *
 * <p>Receives the final scores from the {@link ClientMatchModel} once
 * the model reaches the GAME_ENDED state. The view is read-only: no
 * actions other than "Back to Lobby".
 */
public class WinnerSceneController {

    private static final String STYLE_LEADERBOARD_ROW =
            "-fx-text-fill: #dddddd; -fx-font-size: 16;";

    @FXML private Label winnerLabel;
    @FXML private VBox leaderboardBox;

    /** Called from JavaFXApp.showWinnerScene with the match model. */
    public void setModel(ClientMatchModel model) {
        if (model == null) return;
        // Sort by prestige DESC, tie-break by food DESC.
        // We can't do .reversed() at the end of the chain — that reverses
        // the whole comparator (so the prestige sort becomes ASC).
        List<EndGameScoreView> scores = model.getFinalScores().stream()
                .sorted((a, b) -> {
                    int byPrestige = Integer.compare(b.prestige(), a.prestige());
                    return byPrestige != 0 ? byPrestige
                            : Integer.compare(b.food(), a.food());
                })
                .toList();
        if (!scores.isEmpty()) {
            EndGameScoreView top = scores.get(0);
            winnerLabel.setText("Winner: " + top.nickname()
                    + " (prestige=" + top.prestige() + ", food=" + top.food() + ")");
        }
        leaderboardBox.getChildren().clear();
        int rank = 1;
        for (EndGameScoreView s : scores) {
            Label row = new Label(rank++ + ".  " + s.nickname()
                    + "   prestige=" + s.prestige()
                    + "   food=" + s.food());
            row.setStyle(STYLE_LEADERBOARD_ROW);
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
