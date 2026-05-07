package it.polimi.ingsw.client.view.gui.view;

import it.polimi.ingsw.client.view.gui.controller.ColorChoiceController;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * View class for the Color Choice scene.
 */
public class ColorChoiceView {

    private final ColorChoiceController controller;

    public ColorChoiceView(ColorChoiceController controller) {
        this.controller = controller;
    }

    public Parent createContent() {
        StackPane root = new StackPane();

        ImageView background = new ImageView();
        try {
            background.setImage(new Image(getClass().getResourceAsStream("/images/mesos.loading.jpg")));
            background.setFitWidth(1024);
            background.setFitHeight(768);
        } catch (Exception e) {
            System.err.println("Failed to load background image.");
        }

        VBox overlay = new VBox(30);
        overlay.setAlignment(Pos.CENTER);
        overlay.setStyle("-fx-background-color: rgba(0,0,0,0.6); -fx-padding: 40;");

        //Main Title
        Label title = new Label("CHOOSE YOUR TOTEM");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 36px; -fx-font-weight: bold; -fx-letter-spacing: 5;");

        //Totem Container
        HBox totemsBox = new HBox(20);
        totemsBox.setAlignment(Pos.CENTER);

        //Generate and add the five totem buttons to the horizontal box.
        totemsBox.getChildren().addAll(
                createTotemButton("RED", "/images/Totem/totem_red.png", "#ff4d4d", () -> controller.handleRed()),
                createTotemButton("BLUE", "/images/Totem/totem_blue.png", "#4d94ff", () -> controller.handleBlue()),
                createTotemButton("BLACK", "/images/Totem/totem_black.png", "#ffffff", () -> controller.handleBlack()),
                createTotemButton("YELLOW", "/images/Totem/totem_yellow.png", "#ffff4d", () -> controller.handleYellow()),
                createTotemButton("WHITE", "/images/Totem/totem_white.png", "#f2f2f2", () -> controller.handleWhite())
        );

        //Status Label: Displays waiting instructions at the bottom.
        Label statusLabel = new Label("Wait for your turn to pick a color...");
        statusLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-style: italic;");

        overlay.getChildren().addAll(title, totemsBox, statusLabel);
        root.getChildren().addAll(background, overlay);

        return root;
    }

    /**
     * Helper method: Acts as a factory to create individual totem button modules.
     *
     * @param colorName The display name of the color.
     * @param imagePath The resource path for the totem image.
     * @param textColor The CSS color code for the label text.
     * @param action    The lambda expression containing the controller logic to execute on click.
     * @return A configured VBox containing the button and its label.
     */
    private VBox createTotemButton(String colorName, String imagePath, String textColor, Runnable action) {
        VBox box = new VBox(10);
        box.setAlignment(Pos.CENTER);

        Button button = new Button();
        button.setStyle("-fx-background-color: transparent; -fx-cursor: hand;");

        try {
            ImageView icon = new ImageView(new Image(getClass().getResourceAsStream(imagePath)));
            icon.setFitHeight(200);
            icon.setPreserveRatio(true);
            button.setGraphic(icon);
        } catch (Exception e) {
            System.err.println("Failed to load totem image: " + imagePath);
            button.setText(colorName);
        }

        button.setOnAction(e -> action.run());

        Label label = new Label(colorName);
        label.setStyle("-fx-text-fill: " + textColor + "; -fx-font-weight: bold;");

        box.getChildren().addAll(button, label);
        return box;
    }
}