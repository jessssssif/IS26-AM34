package it.polimi.ingsw.client.view.gui.view;

import it.polimi.ingsw.client.match.ClientController;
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

public class ColorChoiceView {

    private final ColorChoiceController controller;
    private ClientController networkController;

    public ColorChoiceView(ColorChoiceController controller) {
        this.controller = controller;
    }

    public void setNetworkController(ClientController networkController) {
        this.networkController = networkController;
    }

    public Parent createContent() {
        StackPane root = new StackPane();

        ImageView background = new ImageView();
        try {
            Image bgImage = new Image(getClass().getResourceAsStream("/images/mesos.loading.jpg"));
            background.setImage(bgImage);
            background.setFitWidth(1024);
            background.setFitHeight(768);
        } catch (Exception e) {
            System.err.println("Failed to load background image:" + e.getMessage());
        }

        VBox overlay = new VBox(40);
        overlay.setAlignment(Pos.CENTER);
        overlay.setStyle("-fx-background-color: rgba(0,0,0,0.7); -fx-padding: 50;");


        Label title = new Label("CHOOSE YOUR TOTEM");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 40px; -fx-font-weight: bold;");

        HBox totemsBox = new HBox(30);
        totemsBox.setAlignment(Pos.CENTER);


        Label statusLabel = new Label("Wait for your turn to pick a color...");
        statusLabel.setStyle("-fx-text-fill: #dddddd; -fx-font-size: 18px; -fx-font-style: italic;");

        controller.setDependencies(networkController, totemsBox, statusLabel);

        totemsBox.getChildren().addAll(
                createTotemButton("RED", "/images/Totem/totem_red.png", "#ff4d4d", controller::handleRed),
                createTotemButton("BLUE", "/images/Totem/totem_blue.png", "#4d94ff", controller::handleBlue),
                createTotemButton("BLACK", "/images/Totem/totem_black.png", "#ffffff", controller::handleBlack),
                createTotemButton("YELLOW", "/images/Totem/totem_yellow.png", "#ffff4d", controller::handleYellow),
                createTotemButton("WHITE", "/images/Totem/totem_white.png", "#f2f2f2", controller::handleWhite)
        );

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
        VBox box = new VBox(15);
        box.setAlignment(Pos.CENTER);

        Button button = new Button();
        button.setStyle("-fx-background-color: transparent; -fx-cursor: hand; -fx-padding: 10;");

        button.setOnMouseEntered(e -> button.setScaleX(1.1));
        button.setOnMouseEntered(e -> {
            button.setScaleX(1.1);
            button.setScaleY(1.1);
        });
        button.setOnMouseExited(e -> {
            button.setScaleX(1.0);
            button.setScaleY(1.0);
        });

        try {
            ImageView icon = new ImageView(new Image(getClass().getResourceAsStream(imagePath)));
            icon.setFitHeight(220);
            icon.setPreserveRatio(true);
            button.setGraphic(icon);
        } catch (Exception e) {
            button.setText(colorName);
            button.setStyle("-fx-text-fill: white; -fx-font-size: 18px;");
        }

        button.setOnAction(e -> action.run());

        Label label = new Label(colorName);
        label.setStyle("-fx-text-fill: " + textColor + "; -fx-font-weight: bold; -fx-font-size: 20px;");

        box.getChildren().addAll(button, label);
        return box;
    }
}