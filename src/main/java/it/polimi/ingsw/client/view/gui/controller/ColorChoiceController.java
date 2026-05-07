package it.polimi.ingsw.client.view.gui.controller;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;


public class ColorChoiceController {

    private HBox colorBox;

    private Label statusLabel;

    public void handleRed() {
        selectColor("RED");
    }

    public void handleBlue() {
        selectColor("BLUE");
    }

    public void handleBlack() {
        selectColor("BLACK");
    }

    public void handleYellow() {
        selectColor("YELLOW");
    }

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