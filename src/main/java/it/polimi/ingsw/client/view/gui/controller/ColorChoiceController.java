package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.game.model.enums.Color;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Controller for the color-choice scene (FXML-driven).
 *
 * <p>Sends the chosen colour to the {@link ClientMatchController}
 * (injected by the bootstrap via {@link #setMatchController}).
 * The controller call can hit the network, so it runs on a
 * dedicated worker thread, never the JavaFX EDT. The colour box
 * disables itself optimistically the moment the worker is
 * dispatched and re-enables only if the call throws.
 *
 * <p>If somehow the controller is missing (the user shouldn't be on
 * this scene without a live backend), shows an informational alert.
 */
public class ColorChoiceController {

    /**
     * Single-thread executor for the {@code chooseColor} action.
     * Keeps the network call off the JavaFX EDT. Daemon so the JVM
     * can exit cleanly when the window closes.
     */
    private static final ExecutorService ACTION_WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gui-colorchoice-worker");
        t.setDaemon(true);
        return t;
    });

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
            a.setTitle("Info");
            a.setHeaderText(null);
            a.setContentText("Not connected to the server.");
            a.showAndWait();
            return;
        }
        // Optimistic UI: lock the box immediately so the user can't
        // double-click while the call is in flight. Worker thread does
        // the actual remote call; on failure we re-enable on the EDT.
        colorBox.setDisable(true);
        statusLabel.setText("Chosen " + color + ", waiting for other players...");
        ACTION_WORKER.submit(() -> {
            try {
                matchController.chooseColor(color);
            } catch (Exception e) {
                Platform.runLater(() -> {
                    System.err.println("[GUI] chooseColor failed: " + e.getMessage());
                    statusLabel.setText("Could not choose " + color + ": " + e.getMessage());
                    colorBox.setDisable(false);
                });
            }
        });
    }
}
