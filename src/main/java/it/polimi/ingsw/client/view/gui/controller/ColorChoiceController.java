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

    @FXML
    private void initialize() {
        cells   = List.of(cellRed, cellBlue, cellBlack, cellYellow, cellWhite);
        buttons = List.of(btnRed, btnBlue, btnBlack, btnYellow, btnWhite);
    }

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
