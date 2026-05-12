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
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;

import java.util.EnumMap;
import java.util.Map;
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

    @FXML private Label  statusLabel;
    @FXML private Button redButton;
    @FXML private Button blueButton;
    @FXML private Button blackButton;
    @FXML private Button yellowButton;
    @FXML private Button whiteButton;

    private final Map<Color, Button> buttonByColor = new EnumMap<>(Color.class);

    @FXML
    private void initialize() {
        buttonByColor.put(Color.RED,    redButton);
        buttonByColor.put(Color.BLUE,   blueButton);
        buttonByColor.put(Color.BLACK,  blackButton);
        buttonByColor.put(Color.YELLOW, yellowButton);
        buttonByColor.put(Color.WHITE,  whiteButton);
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
        if (matchModel == null) return;
        boolean iAlreadyChose = matchModel.getAssignedColor() != null;
        Set<String> taken = matchModel.getAssignedColors();
        for (Map.Entry<Color, Button> e : buttonByColor.entrySet()) {
            e.getValue().setDisable(iAlreadyChose || taken.contains(e.getKey().name()));
        }
        if (iAlreadyChose && statusLabel != null) {
            statusLabel.setText("Chosen " + matchModel.getAssignedColor()
                    + ", waiting for other players...");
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
        // Optimistic UI: lock the box immediately so the user can't
        // double-click while the call is in flight. Worker thread does
        // the actual remote call; on failure we re-enable on the EDT.
        buttonByColor.values().forEach(b -> b.setDisable(true));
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
