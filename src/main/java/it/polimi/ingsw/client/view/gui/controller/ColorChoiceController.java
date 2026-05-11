package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.game.model.enums.Color;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

/**
 * Controller for the color-choice scene (FXML-driven).
 *
 * <p>Sends the chosen colour to the {@link ClientMatchController}
 * (injected by the bootstrap via {@link #setMatchController}).
 * If no controller is wired (mock mode), shows an informational
 * alert instead.
 */
public class ColorChoiceController {

    private ClientMatchController matchController;

    @FXML private HBox colorBox;
    @FXML private Label statusLabel;

    /** Injection point — call from JavaFXApp.showColorChoiceScene. */
    public void setMatchController(ClientMatchController matchController) {
        this.matchController = matchController;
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
            a.setTitle("Mock");
            a.setHeaderText(null);
            a.setContentText("Color choice not wired to backend in this build.");
            a.showAndWait();
            return;
        }
        try {
            matchController.chooseColor(color);
            colorBox.setDisable(true);
            statusLabel.setText("Chosen " + color + ", waiting for other players...");
        } catch (Exception e) {
            System.err.println("[GUI] chooseColor failed: " + e.getMessage());
            colorBox.setDisable(false);
        }
    }
}
