package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.view.GuiClientView;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Controller for the end-game / winner scene.
 *
 * <p>Displays the winner's name with prestige/food icons, the final
 * scores of the match, and (if available) the all-time leaderboard
 * for games with the same player count plus the local player's
 * historic position.
 */
public class WinnerSceneController {

    @FXML private HBox winnerBox;
    @FXML private VBox leaderboardBox;
    @FXML private Label terminationReasonLabel;
    @FXML private Label myPositionLabel;
    @FXML private Button toggleHistoricButton;
    @FXML private ScrollPane historicScrollPane;
    @FXML private VBox historicLeaderboardBox;
    private String myNickname;

    /**
     * Called from {@code JavaFXApp.showWinnerScene} with the final match
     * model. Populates every section of the scene from
     * {@link ClientMatchModel}'s end-of-match state:
     * <ul>
     *   <li>{@link ClientMatchModel#getMatchTerminationReason()} — if
     *       present, shown in {@link #terminationReasonLabel} (e.g. a normal
     *       win vs. the FA4 all-but-one-disconnected timeout, see
     *       {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1);</li>
     *   <li>{@link ClientMatchModel#getFinalScores()} — sorted by prestige
     *       then food (descending) and rendered as the winner banner
     *       ({@link #buildWinnerRow}) and per-match leaderboard
     *       ({@link #buildLeaderboard});</li>
     *   <li>{@link ClientMatchModel#getLeaderboard()} — the all-time
     *       leaderboard for this player count, rendered by
     *       {@link #buildHistoricSection}.</li>
     * </ul>
     * No-op if {@code model} is {@code null}.
     */
    public void setModel(ClientMatchModel model) {
        if (model == null) return;
        myNickname = model.getNickname();

        String reason = model.getMatchTerminationReason();
        if (reason != null && !reason.isBlank()) {
            terminationReasonLabel.setText(reason);
            terminationReasonLabel.setVisible(true);
            terminationReasonLabel.setManaged(true);
        }

        List<EndGameScoreView> scores = model.getFinalScores().stream()
                .sorted((a, b) -> {
                    int byPrestige = Integer.compare(b.prestige(), a.prestige());
                    return byPrestige != 0 ? byPrestige
                            : Integer.compare(b.food(), a.food());
                })
                .toList();

        buildWinnerRow(scores);
        buildLeaderboard(scores);
        buildHistoricSection(model);
    }

    // ── Historic leaderboard ────────────────────────────────────────────────────

    /**
     * Builds the collapsible all-time leaderboard for the match's player
     * count from {@link ClientMatchModel#getLeaderboard()}, and sets
     * {@link #myPositionLabel} to this player's rank
     * ({@link ClientMatchModel#getMyLeaderboardPosition()}) among
     * {@link ClientMatchModel#getLeaderboardPlayerCount()}-player games. If
     * no leaderboard entries are available, hides the whole section via
     * {@link #setHistoricVisible}.
     */
    private void buildHistoricSection(ClientMatchModel model) {
        List<LeaderboardEntryView> entries = model.getLeaderboard();
        int playerCount = model.getLeaderboardPlayerCount();
        int myPos = model.getMyLeaderboardPosition();

        if (entries.isEmpty()) {
            setHistoricVisible(false);
            return;
        }

        int total = entries.size();
        myPositionLabel.setText(myPos > 0
                ? "Sei #" + myPos + " su " + total + " partite a " + playerCount + " giocatori."
                : "Classifica disponibile per le partite a " + playerCount + " giocatori.");

        historicLeaderboardBox.getChildren().clear();
        historicLeaderboardBox.getChildren().add(buildHistoricHeader());
        for (LeaderboardEntryView e : entries) {
            historicLeaderboardBox.getChildren().add(buildHistoricRow(e));
        }

        setHistoricVisible(true);
        toggleHistoricButton.setText("Mostra classifica completa");
        historicScrollPane.setVisible(false);
        historicScrollPane.setManaged(false);
    }

    /** Shows or hides the "my position" label and the toggle button for the historic leaderboard section. */
    private void setHistoricVisible(boolean visible) {
        myPositionLabel.setVisible(visible);
        myPositionLabel.setManaged(visible);
        toggleHistoricButton.setVisible(visible);
        toggleHistoricButton.setManaged(visible);
    }

    /** Toggle button: shows/hides the full historic leaderboard {@link ScrollPane}, updating the button label accordingly. */
    @FXML
    private void handleToggleHistoric() {
        boolean nowVisible = !historicScrollPane.isVisible();
        historicScrollPane.setVisible(nowVisible);
        historicScrollPane.setManaged(nowVisible);
        toggleHistoricButton.setText(nowVisible
                ? "Nascondi classifica completa"
                : "Mostra classifica completa");
    }

    /** Builds the column-header row (Rank/Nickname/PP/Food/Date) for the historic leaderboard. */
    private HBox buildHistoricHeader() {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(2, 8, 6, 8));
        Label[] cols = {
                styledHeader("Rank", 60),
                styledHeader("Nickname", 180),
                styledHeader("PP", 60),
                styledHeader("Food", 60),
                styledHeader("Date", 100)
        };
        for (Label c : cols) row.getChildren().add(c);
        return row;
    }

    /** Builds one historic-leaderboard row for {@code e}, highlighted if it belongs to {@link #myNickname}. */
    private HBox buildHistoricRow(LeaderboardEntryView e) {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(3, 8, 3, 8));

        boolean isMe = e.nickname().equals(myNickname);
        if (isMe) {
            row.setStyle("-fx-background-color: rgba(255,215,0,0.18); -fx-background-radius: 4;");
        }

        row.getChildren().addAll(
                styledCell("#" + e.rank(), 60, isMe),
                styledCell(isMe ? e.nickname() + " (you)" : e.nickname(), 180, isMe),
                styledCell(String.valueOf(e.prestige()), 60, isMe),
                styledCell(String.valueOf(e.food()), 60, isMe),
                styledCell(e.gameDate(), 100, isMe)
        );
        return row;
    }

    /** Builds a bold, gold-coloured header {@link Label} fixed to {@code width}. */
    private static Label styledHeader(String text, double width) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill: #ffd060; -fx-font-size: 13; -fx-font-weight: bold;");
        l.setMinWidth(width);
        return l;
    }

    /** Builds a data {@link Label} fixed to {@code width}; {@code highlight} brightens/bolds it for "this is me" rows. */
    private static Label styledCell(String text, double width, boolean highlight) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill: " + (highlight ? "#fff5d0" : "#e8d8b0")
                + "; -fx-font-size: 13;"
                + (highlight ? " -fx-font-weight: bold;" : ""));
        l.setMinWidth(width);
        return l;
    }

    // ── Winner banner ──────────────────────────────────────────────────────────

    /** Renders the trophy banner for the highest-ranked entry of {@code scores} (assumed already sorted); no-op if empty. */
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

    /** Renders one ranked row per entry of {@code scores} (assumed already sorted), 1-based rank order. */
    private void buildLeaderboard(List<EndGameScoreView> scores) {
        leaderboardBox.getChildren().clear();
        int rank = 1;
        for (EndGameScoreView s : scores) {
            leaderboardBox.getChildren().add(buildRow(rank++, s));
        }
    }

    /** Builds one match-leaderboard row for {@code s} at {@code rank} (medal for top 3), highlighted if it belongs to {@link #myNickname}. */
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

    /** Fixed-width invisible spacer used to separate stat groups in a row. */
    private static Region spacer(double width) {
        Region r = new Region();
        r.setMinWidth(width);
        r.setMaxWidth(width);
        return r;
    }

    // ── Navigation ─────────────────────────────────────────────────────────────

    /**
     * "Back to lobby" button: unregisters from {@link GameNotificationService},
     * notifies {@link GuiClientView#onUserReturnedToLobby()} so the in-game
     * model state is reset, switches to the lobby scene, and refreshes the
     * open-room list on a background thread — while in-game the client
     * missed every {@code ROOM_CREATED}/{@code ROOM_UPDATED} for other rooms,
     * so the list shown would otherwise be stale.
     */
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
        // Ask the server for a fresh room list: while we were in-game we
        // missed every ROOM_CREATED/UPDATED for other rooms.
        ClientLobbyController lc = JavaFXApp.getLobbyController();
        if (lc != null) {
            GuiBackgroundExecutor.submit(() -> {
                try { lc.refreshOpenRooms(); }
                catch (Exception ex) {
                    System.err.println("[GUI] refreshOpenRooms after game failed: "
                            + ex.getMessage());
                }
            });
        }
    }
}
