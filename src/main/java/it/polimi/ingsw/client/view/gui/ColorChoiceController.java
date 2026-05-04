package it.polimi.ingsw.client.view.gui;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;


public class ColorChoiceController {

    @FXML
    private HBox colorBox;

    @FXML
    private Label statusLabel;

    @FXML
    public void handleRed() {
        selectColor("RED");
    }

    @FXML
    public void handleBlue() {
        selectColor("BLUE");
    }

    @FXML
    public void handleBlack() {
        selectColor("BLACK");
    }

    @FXML
    public void handleYellow() {
        selectColor("YELLOW");
    }

    @FXML
    public void handleWhite() {
        selectColor("WHITE");
    }

    private void selectColor(String color) {

        System.out.println("You selected: " + color);
        try {
            colorBox.setDisable(true);
            statusLabel.setText("Choose " + color + "，waiting for other player");
            System.out.println("Selection sent to server. Waiting for game start...");

        } catch (Exception e) {
            System.err.println("Failed to send color selection: " + e.getMessage());
            colorBox.setDisable(false);
        }
    }
}