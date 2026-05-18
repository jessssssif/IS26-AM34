package it.polimi.ingsw.client.view.gui.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.stage.Stage;

import java.util.Optional;

/**
 * Controller for the create-room dialog (FXML-driven). Captures the
 * chosen target-player count (2..5) and exposes it via {@link #getResult}.
 * The dialog is modal; the host scene reads the result after the Stage
 * closes. No backend dependency — pure view-level interaction.
 */
public class CreateRoomDialogController {

    private static final String BTN_BASE =
            "-fx-font-size: 24; -fx-font-weight: bold; -fx-background-radius: 6; -fx-border-radius: 6; -fx-border-width: 1;";
    private static final String BTN_UNSELECTED =
            BTN_BASE + " -fx-background-color: #3c3f41; -fx-text-fill: #ffffff; -fx-border-color: #4d4d4d;";
    private static final String BTN_SELECTED =
            BTN_BASE + " -fx-background-color: #4CAF50; -fx-text-fill: #ffffff; -fx-border-color: #4CAF50;";

    @FXML private ToggleGroup playerGroup;
    @FXML private ToggleButton btn2;
    @FXML private ToggleButton btn3;
    @FXML private ToggleButton btn4;
    @FXML private ToggleButton btn5;
    @FXML private Button createBtn;

    private Integer result;

    @FXML
    private void initialize() {
        btn2.setUserData(2);
        btn3.setUserData(3);
        btn4.setUserData(4);
        btn5.setUserData(5);
        btn4.setSelected(true);
        applyStyles();
        playerGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT == null && oldT != null) oldT.setSelected(true);
            applyStyles();
        });
    }

    private void applyStyles() {
        Toggle selected = playerGroup.getSelectedToggle();
        for (ToggleButton b : new ToggleButton[]{btn2, btn3, btn4, btn5}) {
            b.setStyle(b == selected ? BTN_SELECTED : BTN_UNSELECTED);
        }
    }

    @FXML
    private void handleCreate() {
        Toggle selected = playerGroup.getSelectedToggle();
        if (selected != null) result = (Integer) selected.getUserData();
        closeStage();
    }

    @FXML
    private void handleCancel() {
        result = null;
        closeStage();
    }

    private void closeStage() {
        ((Stage) createBtn.getScene().getWindow()).close();
    }

    /** @return the chosen player count, or empty if Cancel was pressed. */
    public Optional<Integer> getResult() {
        return Optional.ofNullable(result);
    }
}
