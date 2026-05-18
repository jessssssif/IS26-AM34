package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.game.model.enums.Color;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;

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

    @FXML private HBox colorBox;
    @FXML private Label statusLabel;

    /** Injection point — call from JavaFXApp.showColorChoiceScene. */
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
        if (matchModel == null || colorBox == null) return;
        String myColor      = matchModel.getAssignedColor();
        boolean iAlreadyChose = myColor != null;
        Set<String> taken   = matchModel.getAssignedColors();

        for (Node node : colorBox.getChildren()) {
            if (!(node instanceof VBox vbox)) continue;
            Button btn = null;
            for (Node child : vbox.getChildren()) {
                if (child instanceof Button b) { btn = b; break; }
            }
            if (btn == null) continue;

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

    @FXML private void handleRed()    { selectColor(Color.RED); }
    @FXML private void handleBlue()   { selectColor(Color.BLUE); }
    @FXML private void handleBlack()  { selectColor(Color.BLACK); }
    @FXML private void handleYellow() { selectColor(Color.YELLOW); }
    @FXML private void handleWhite()  { selectColor(Color.WHITE); }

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
        // Optimistic UI: disable all buttons immediately. colorBox children
        // are VBoxes (not Buttons), so we must traverse one level deeper.
        for (Node node : colorBox.getChildren()) {
            if (!(node instanceof VBox vbox)) continue;
            for (Node child : vbox.getChildren()) {
                if (child instanceof Button btn) btn.setDisable(true);
            }
        }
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
