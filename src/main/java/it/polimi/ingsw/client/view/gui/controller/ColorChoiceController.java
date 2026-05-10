package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.ClientController;
import it.polimi.ingsw.game.model.enums.Color; // 使用项目定义的 Enum
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

public class ColorChoiceController {

    private ClientController networkController; // 增加网络控制器引用
    private HBox colorBox;
    private Label statusLabel;

    public void setDependencies(ClientController networkController, HBox colorBox, Label statusLabel) {
        this.networkController = networkController;
        this.colorBox = colorBox;
        this.statusLabel = statusLabel;
    }

    public void handleRed() { selectColor(Color.RED); }
    public void handleBlue() { selectColor(Color.BLUE); }
    public void handleBlack() { selectColor(Color.BLACK); }
    public void handleYellow() { selectColor(Color.YELLOW); }
    public void handleWhite() { selectColor(Color.WHITE); }

    private void selectColor(Color color) {
        System.out.println("You selected: " + color);
        try {
            if (networkController != null) {
                networkController.chooseColor(color);
            }

            if (colorBox != null) colorBox.setDisable(true);
            if (statusLabel != null) {
                statusLabel.setText("Chosen " + color + "，waiting for other player...");
            }

        } catch (Exception e) {
            System.err.println("Failed to send color selection: "+ e.getMessage());
            if (colorBox != null) colorBox.setDisable(false);
        }
    }
}