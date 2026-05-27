package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.view.GuiClientView;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Controller for the end-game / winner scene.
 *
 * <p>Displays the winner's name with prestige/food icons, then a frosted
 * leaderboard panel with icon-based rows for every player.
 */
public class WinnerSceneController {

    @FXML private HBox winnerBox;
    @FXML private VBox leaderboardBox;
    private String myNickname;

    /** Called from JavaFXApp.showWinnerScene with the match model. */
    public void setModel(ClientMatchModel model) {
        if (model == null) return;
        myNickname = model.getNickname();

        List<EndGameScoreView> scores = model.getFinalScores().stream()
                .sorted((a, b) -> {
                    int byPrestige = Integer.compare(b.prestige(), a.prestige());
                    return byPrestige != 0 ? byPrestige
                            : Integer.compare(b.food(), a.food());
                })
                .toList();

        buildWinnerRow(scores);
        buildLeaderboard(scores);
    }

    // ── Winner banner ──────────────────────────────────────────────────────────

    private void buildWinnerRow(List<EndGameScoreView> scores) {
        winnerBox.getChildren().clear();
        if (scores.isEmpty()) return;

        EndGameScoreView top = scores.get(0);

        Label crown = new Label("🏆");
        crown.setStyle("-fx-font-size: 38;");

        Label name = new Label(top.nickname());
        name.setStyle("-fx-text-fill: #ffd700; -fx-font-size: 34;"
                    + "-fx-font-weight: bold;"
                    + "-fx-effect: dropshadow(gaussian,rgba(0,0,0,0.8),6,0,0,1);");

        winnerBox.getChildren().addAll(crown, name, spacer(16));
        winnerBox.getChildren().addAll(iconStat("icon_prestige.png", top.prestige(), 26));
        winnerBox.getChildren().add(spacer(10));
        winnerBox.getChildren().addAll(iconStat("icon_food.png", top.food(), 26));
    }

    // ── Leaderboard ────────────────────────────────────────────────────────────

    private void buildLeaderboard(List<EndGameScoreView> scores) {
        leaderboardBox.getChildren().clear();
        int rank = 1;
        for (EndGameScoreView s : scores) {
            leaderboardBox.getChildren().add(buildRow(rank++, s));
        }
    }

    private HBox buildRow(int rank, EndGameScoreView s) {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(4, 8, 4, 8));

        boolean isMe = s.nickname().equals(myNickname);
        if (isMe) {
            row.setStyle("-fx-background-color: rgba(255,215,0,0.12); -fx-background-radius: 6;");
        }

        // Rank medal
        String medal = switch (rank) {
            case 1 -> "🥇";
            case 2 -> "🥈";
            case 3 -> "🥉";
            default -> rank + ".";
        };
        Label rankLbl = new Label(medal);
        rankLbl.setStyle("-fx-font-size: 20; -fx-min-width: 36;");

        // Nickname
        Label nick = new Label(isMe ? s.nickname() + " (you)" : s.nickname());
        nick.setStyle("-fx-text-fill: #ffffff; -fx-font-size: 18; -fx-font-weight: bold;");
        nick.setMinWidth(140);

        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);

        // Prestige with star icon
        HBox prestBox = iconStatBox("icon_prestige.png", s.prestige());

        // Food with food icon
        HBox foodBox = iconStatBox("icon_food.png", s.food());

        row.getChildren().addAll(rankLbl, nick, gap, prestBox, spacer(16), foodBox);
        return row;
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    /** Returns [ImageView, Label] nodes for an icon+value pair (inline use). */
    private static java.util.List<javafx.scene.Node> iconStat(String icon, int value, double size) {
        ImageView iv = GameImageLoader.loadIcon(icon, size);
        if (iv != null) {
            String tooltip = icon.contains("prestige") ? "Prestige"
                           : icon.contains("food")     ? "Food"
                           : null;
            if (tooltip != null) javafx.scene.control.Tooltip.install(iv, new javafx.scene.control.Tooltip(tooltip));
        }
        Label lbl = new Label(String.valueOf(value));
        lbl.setStyle("-fx-text-fill: white; -fx-font-size: " + (int)(size * 0.85)
                   + "; -fx-font-weight: bold;");
        lbl.setMinWidth(size * 2);
        lbl.setAlignment(Pos.CENTER_RIGHT);
        return iv != null
                ? java.util.List.of(iv, lbl)
                : java.util.List.of(lbl);
    }

    /** Returns an HBox containing an icon + value label at the leaderboard size. */
    private static HBox iconStatBox(String icon, int value) {
        HBox box = new HBox(5);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(iconStat(icon, value, 18));
        return box;
    }

    private static Region spacer(double width) {
        Region r = new Region();
        r.setMinWidth(width);
        r.setMaxWidth(width);
        return r;
    }

    // ── Navigation ─────────────────────────────────────────────────────────────

    @FXML
    private void handleBack() {
        GameNotificationService.unregister();
        GuiClientView view = JavaFXApp.getGuiView();
        if (view != null) view.onUserReturnedToLobby();
        try {
            JavaFXApp.showLobbyScene();
        } catch (Exception e) {
            System.err.println("[GUI] showLobbyScene failed: " + e.getMessage());
        }
    }
}
