package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.game.model.enums.Color;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;

import java.util.List;
import java.util.Set;


/**
 * Controller for the color-choice scene (FXML-driven). Delegates the
 * chosen colour to {@link ClientMatchController} (injected via
 * {@link #setDependencies}) on a worker thread. Colour box disables
 * optimistically on dispatch; re-enables on error.
 */
public class ColorChoiceController implements ModelListener {

    private ClientMatchController matchController;
    private ClientMatchModel matchModel;

    @FXML private Label statusLabel;
    @FXML private VBox cellRed, cellBlue, cellBlack, cellYellow, cellWhite;
    @FXML private Button btnRed, btnBlue, btnBlack, btnYellow, btnWhite;

    private List<VBox> cells;
    private List<Button> buttons;

    /** FXML lifecycle hook: collects the per-colour cells/buttons into indexed lists for {@link #refreshUiFromModel}. */
    @FXML
    private void initialize() {
        cells   = List.of(cellRed, cellBlue, cellBlack, cellYellow, cellWhite);
        buttons = List.of(btnRed, btnBlue, btnBlack, btnYellow, btnWhite);
    }

    /**
     * Injection point — call from {@code JavaFXApp.showColorChoiceScene}.
     * Swaps the registered {@link ModelListener} from any previous model to
     * {@code model} and immediately refreshes the UI from its current state
     * (so a re-entered scene reflects colours already taken).
     *
     * @param controller used to forward the player's colour pick
     * @param model      the match model observed for colour-assignment updates
     */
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

    /**
     * {@link ModelListener} callback: the match model changed (e.g.
     * {@code COLOR_ASSIGNED}/{@code COLOR_TAKEN} applied). Re-renders on the
     * JavaFX Application Thread via {@code Platform.runLater}.
     */
    @Override
    public void onChanged() {
        Platform.runLater(this::refreshUiFromModel);
    }

    /**
     * Re-renders all five colour cells from {@link ClientMatchModel}: once
     * this player has chosen a colour, all buttons are disabled and only the
     * chosen cell stays highlighted; until then, colours already taken by
     * other players ({@link ClientMatchModel#getAssignedColors()}) are
     * disabled and dimmed, and the remaining cells get hover-scale effects.
     */
    private void refreshUiFromModel() {
        if (matchModel == null || buttons == null) return;
        String myColor      = matchModel.getAssignedColor();
        boolean iAlreadyChose = myColor != null;
        Set<String> taken   = matchModel.getAssignedColors();

        for (int i = 0; i < buttons.size(); i++) {
            Button btn = buttons.get(i);
            VBox vbox  = cells.get(i);

            String colorName = btn.getText();
            boolean isMyColor      = colorName.equals(myColor);
            boolean isTakenByOther = !isMyColor && taken.contains(colorName);

            if (iAlreadyChose) {
                btn.setDisable(true);
                vbox.setOpacity(isMyColor ? 1.0 : 0.28);
                vbox.setScaleX(isMyColor ? 1.18 : 1.0);
                vbox.setScaleY(isMyColor ? 1.18 : 1.0);
                vbox.setOnMouseEntered(null);
                vbox.setOnMouseExited(null);
            } else {
                btn.setDisable(isTakenByOther);
                vbox.setOpacity(isTakenByOther ? 0.28 : 1.0);
                vbox.setScaleX(1.0);
                vbox.setScaleY(1.0);
                if (!isTakenByOther) {
                    vbox.setOnMouseEntered(e -> { vbox.setScaleX(1.38); vbox.setScaleY(1.38); });
                    vbox.setOnMouseExited(e  -> { vbox.setScaleX(1.0);  vbox.setScaleY(1.0);  });
                } else {
                    vbox.setOnMouseEntered(null);
                    vbox.setOnMouseExited(null);
                }
            }
        }

        if (iAlreadyChose && statusLabel != null) {
            statusLabel.setText("Chosen " + myColor + ", waiting for other players...");
        }
    }

    // FXML button handlers, one per colour cell — all delegate to selectColor.
    @FXML private void handleRed()    { selectColor(Color.RED); }
    @FXML private void handleBlue()   { selectColor(Color.BLUE); }
    @FXML private void handleBlack()  { selectColor(Color.BLACK); }
    @FXML private void handleYellow() { selectColor(Color.YELLOW); }
    @FXML private void handleWhite()  { selectColor(Color.WHITE); }

    /**
     * Submits {@code color} as this player's totem colour. Optimistically
     * disables every colour button and updates the status label immediately
     * (before the server confirms), then sends {@code chooseColor} on
     * {@link GuiBackgroundExecutor} so the JavaFX Application Thread is not
     * blocked by the network call. If the call throws, the failure is
     * reported in {@code statusLabel} and the UI is re-enabled via
     * {@link #refreshUiFromModel}.
     *
     * <p>If {@link #matchController} is {@code null} (not yet connected),
     * shows an informational {@link Alert} instead.
     *
     * @param color the colour this player is choosing
     */
    private void selectColor(Color color) {
        System.out.println("GUI: chose " + color);
        if (matchController == null) {
            Alert a = new Alert(Alert.AlertType.INFORMATION);
            a.setTitle("Info");
            a.setHeaderText(null);
            a.setContentText("Not connected to the server.");
            a.showAndWait();
            return;
        }
        // Optimistic UI: disable all colour buttons immediately.
        for (Button btn : buttons) btn.setDisable(true);
        statusLabel.setText("Chosen " + color + ", waiting for other players...");
        GuiBackgroundExecutor.submit(() -> {
            try {
                matchController.chooseColor(color);
            } catch (Exception e) {
                Platform.runLater(() -> {
                    System.err.println("[GUI] chooseColor failed: " + e.getMessage());
                    statusLabel.setText("Could not choose " + color + ": " + e.getMessage());
                    refreshUiFromModel();
                });
            }
        });
    }
}
