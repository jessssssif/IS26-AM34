package it.polimi.ingsw.client.view.gui.view;

import it.polimi.ingsw.client.view.gui.controller.GameSceneController;
import it.polimi.ingsw.game.model.cards.*;
import it.polimi.ingsw.game.model.cards.character.*;
import it.polimi.ingsw.game.model.enums.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GameCenterSceneView {
    private final GameSceneController controller;

    public GameCenterSceneView(GameSceneController controller) {
        this.controller = controller;
        // Initialize a mock game with 4 players
        this.controller.initializeMockGame(4);
    }

    public Parent createContent() {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #2b2622;");

        // Right Sidebar: Displays opponents' stats and hand icons
        root.setRight(createSidebar());
        // Center Area: Main market, offer track, and player's hand
        root.setCenter(createMainMarket());

        return root;
    }

    private ScrollPane createMainMarket() {
        VBox layout = new VBox(20);
        layout.setPadding(new Insets(20));
        layout.setAlignment(Pos.TOP_CENTER);

        // --- 1. Upper Market ---
        List<Card> upper = new ArrayList<>();
        upper.addAll(controller.getAvailableBuildings());
        upper.addAll(controller.getUpperRowCards());
        FlowPane upperGrid = createGrid(sortCardsForDisplay(upper), 10);

        // --- 2. Middle Section (LeadBoard + Offer Track) ---
        HBox middleSection = new HBox(30);
        middleSection.setAlignment(Pos.CENTER);

        Node leadBoardNode = createLeadBoardNode();

        HBox offerTrack = new HBox(10);
        offerTrack.setAlignment(Pos.CENTER);
        offerTrack.setStyle("-fx-background-color: rgba(0,0,0,0.3); -fx-background-radius: 10; -fx-padding: 15;");
        for (String pos : controller.getOfferPositions()) {
            offerTrack.getChildren().add(createOfferNode(pos));
        }
        middleSection.getChildren().addAll(leadBoardNode, offerTrack);

        // --- 3. Lower Market ---
        FlowPane lowerGrid = createGrid(sortCardsForDisplay(controller.getLowerRowCards()), 15);

        // --- 4. My Hand Area (Using Icons) ---
        VBox myHandArea = new VBox(10);
        myHandArea.setAlignment(Pos.CENTER);
        myHandArea.setPadding(new Insets(10));
        myHandArea.setStyle("-fx-background-color: #1e1a17; -fx-background-radius: 10; -fx-border-color: #443c35; -fx-border-radius: 10;");

        Label handLabel = new Label("YOUR TRIBE (HAND)");
        handLabel.setStyle("-fx-text-fill: #ffd54f; -fx-font-weight: bold; -fx-font-size: 14;");
        HBox iconsBox = createHandIconsBox(controller.getMyPlayer().handIcons);

        Label myStats = new Label(String.format("🍖 FOOD: %d    ⭐ PRESTIGE: %d", controller.getMyPlayer().food, controller.getMyPlayer().prestige));
        myStats.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");

        myHandArea.getChildren().addAll(handLabel, myStats, iconsBox);

        // Assemble the main layout
        layout.getChildren().addAll(
                new Label("UPPER MARKET") {{ setStyle("-fx-text-fill: #ffd54f; -fx-font-weight: bold;"); }},
                upperGrid,
                middleSection,
                new Label("LOWER MARKET") {{ setStyle("-fx-text-fill: #ffd54f; -fx-font-weight: bold;"); }},
                lowerGrid,
                new Separator(),
                myHandArea
        );

        ScrollPane sp = new ScrollPane(layout);
        sp.setFitToWidth(true);
        sp.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        return sp;
    }

    /**
     * Creates the right sidebar displaying opponents' details and hand icons.
     */
    private ScrollPane createSidebar() {
        VBox side = new VBox(20);
        side.setPadding(new Insets(20));
        side.setStyle("-fx-background-color: #1b1b1b;");
        side.setAlignment(Pos.TOP_CENTER);

        Label title = new Label("OPPONENTS");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 18; -fx-font-weight: bold;");
        side.getChildren().addAll(title, new Separator());

        for (GameSceneController.MockPlayer opp : controller.getOpponents()) {
            VBox oppBox = new VBox(8);
            oppBox.setStyle("-fx-background-color: #2b2b2b; -fx-padding: 10; -fx-background-radius: 8;");

            Label nameL = new Label(opp.name);
            nameL.setStyle("-fx-text-fill: #ffd54f; -fx-font-weight: bold;");

            Label statsL = new Label(String.format("🍖 %d   ⭐ %d", opp.food, opp.prestige));
            statsL.setStyle("-fx-text-fill: #81c784;");

            // Opponent's hand icons
            HBox oppIcons = createHandIconsBox(opp.handIcons);

            oppBox.getChildren().addAll(nameL, statsL, oppIcons);
            side.getChildren().add(oppBox);
        }

        ScrollPane sp = new ScrollPane(side);
        sp.setPrefWidth(220);
        sp.setFitToWidth(true);
        sp.setStyle("-fx-background: transparent; -fx-background-color: transparent; -fx-border-color: #333; -fx-border-width: 0 0 0 2;");
        return sp;
    }

    /**
     * Generates a horizontal box containing scaled icons representing characters in hand.
     */
    private HBox createHandIconsBox(Map<CharacterType, Integer> hand) {
        HBox box = new HBox(15);
        box.setAlignment(Pos.CENTER);

        for (Map.Entry<CharacterType, Integer> entry : hand.entrySet()) {
            CharacterType type = entry.getKey();
            int count = entry.getValue();

            String iconFile = "";
            switch (type) {
                case HUNTER: iconFile = "icon_hunter.png"; break;
                case SHAMAN: iconFile = "icon_shaman.png"; break;
                case CONSTRUCTOR: iconFile = "icon_builder.png"; break;
                case INVENTOR: iconFile = "icon_inventor.png"; break;
                case ARTIST: iconFile = "icon_artist.png"; break;
                case PICKER: iconFile = "icon_gatherer.png"; break;
                default: iconFile = "icon_characters_count.png"; break;
            }

            String path = "/images/Character_Icon/" + iconFile;

            HBox singleIconBox = new HBox(5);
            singleIconBox.setAlignment(Pos.CENTER);

            try {
                InputStream is = getClass().getResourceAsStream(path);
                if (is == null) throw new Exception();
                ImageView iv = new ImageView(new Image(is));
                iv.setFitHeight(30);
                iv.setPreserveRatio(true);
                singleIconBox.getChildren().add(iv);
            } catch (Exception e) {
                // Fallback text if the icon image is missing
                Label fallback = new Label("[" + type + "]");
                fallback.setStyle("-fx-text-fill: gray;");
                singleIconBox.getChildren().add(fallback);
            }

            Label countL = new Label("x" + count);
            countL.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
            singleIconBox.getChildren().add(countL);

            box.getChildren().add(singleIconBox);
        }
        return box;
    }

    /**
     * Creates the LeadBoard node. Attempts multiple extensions to prevent load failures.
     */
    private Node createLeadBoardNode() {
        int pc = controller.getPlayerCount();

        // Safety net: default to 4 players if uninitialized
        if (pc == 0) {
            pc = 4;
        }

        String basePath = "/images/LeadBoard/leadboardFor" + pc + "Player";

        // Universal extension scanner
        String[] pathsToTry = {
                basePath + ".png",
                basePath + ".jpg",
                basePath + ".PNG",
                basePath + ".JPG",
                "/images/Leadboard/leadboardFor" + pc + "Player.png"
        };

        for (String path : pathsToTry) {
            try {
                InputStream is = getClass().getResourceAsStream(path);
                if (is != null) {
                    ImageView iv = new ImageView(new Image(is));
                    iv.setFitHeight(140);
                    iv.setPreserveRatio(true);
                    return iv;
                }
            } catch (Exception ignored) {
            }
        }

        // If all attempts fail, display the exact path with text wrapping
        Label errorBox = new Label("NO LEADBOARD\n" + pathsToTry[0]);
        errorBox.setPrefSize(160, 140);
        errorBox.setWrapText(true);
        errorBox.setStyle("-fx-background-color: #8b0000; -fx-text-fill: white; -fx-alignment: center; -fx-text-alignment: center; -fx-border-color: #ffd54f; -fx-font-size: 11;");
        return errorBox;
    }

    /**
     * Creates an individual Offer Track node (A-G).
     */
    private VBox createOfferNode(String posLetter) {
        VBox box = new VBox();
        box.setAlignment(Pos.CENTER);

        String path = "/images/OfferCard/offercard_" + posLetter + ".png";
        try {
            InputStream is = getClass().getResourceAsStream(path);
            if (is == null) throw new Exception();
            ImageView iv = new ImageView(new Image(is));
            iv.setFitHeight(130);
            iv.setPreserveRatio(true);
            iv.setStyle("-fx-effect: dropshadow(three-pass-box, rgba(255,213,79,0.3), 5, 0, 0, 0);");
            box.getChildren().add(iv);
        } catch (Exception e) {
            Label fallback = new Label(posLetter);
            fallback.setPrefSize(90, 130);
            fallback.setStyle("-fx-background-color: #3d3d3d; -fx-text-fill: #ffd54f; -fx-alignment: center; -fx-border-color: #ffd54f;");
            box.getChildren().add(fallback);
        }
        return box;
    }

    private FlowPane createGrid(List<Card> cards, double hGap) {
        FlowPane grid = new FlowPane(hGap, 15);
        grid.setAlignment(Pos.CENTER);
        for (Card card : cards) grid.getChildren().add(createCardNode(card));
        return grid;
    }

    /**
     * Creates a standard card node and resolves its image path dynamically.
     */
    private VBox createCardNode(Card card) {
        VBox container = new VBox();
        container.setAlignment(Pos.CENTER);
        String fullPath = getImagePath(card);

        try {
            InputStream is = getClass().getResourceAsStream(fullPath);
            // Fallbacks for case sensitivity and duplicate cards
            if (is == null) is = getClass().getResourceAsStream(fullPath.replace(".jpg", ".Jpg"));
            if (is == null) is = getClass().getResourceAsStream(fullPath.replace(".jpg", "_2.jpg"));

            if (is == null) throw new Exception();

            ImageView iv = new ImageView(new Image(is));
            iv.setFitHeight(115); // Scaled down for a cleaner single-row layout
            iv.setPreserveRatio(true);

            // Hover animation
            iv.setOnMouseEntered(e -> { iv.setScaleX(1.1); iv.setScaleY(1.1); });
            iv.setOnMouseExited(e -> { iv.setScaleX(1.0); iv.setScaleY(1.0); });

            container.getChildren().add(iv);
        } catch (Exception e) {
            Button btn = new Button(card.getCardType() + "\n" + card.getEra());
            btn.setPrefSize(75, 115);
            btn.setStyle("-fx-base: #3d3d3d; -fx-text-fill: white; -fx-font-size: 10;");
            container.getChildren().add(btn);
        }
        container.setOnMouseClicked(e -> controller.handleCardSelection(card.toString()));
        return container;
    }

    /**
     * Sorts cards for display: Event (First) -> Building -> Character (Last).
     */
    private List<Card> sortCardsForDisplay(List<Card> cards) {
        if (cards == null) return new ArrayList<>();
        List<Card> sorted = new ArrayList<>(cards);
        sorted.sort((c1, c2) -> {
            int p1 = (c1.getCardType() == CardType.EVENT) ? 0 : (c1.getCardType() == CardType.BUILDING ? 1 : 2);
            int p2 = (c2.getCardType() == CardType.EVENT) ? 0 : (c2.getCardType() == CardType.BUILDING ? 1 : 2);
            return Integer.compare(p1, p2);
        });
        return sorted;
    }

    /**
     * Resolves the correct image path based on object properties without using instanceof.
     */
    private String getImagePath(Card card) {
        String era = card.getEra().toString();
        CardType topType = card.getCardType();
        String folderPrefix = (topType == CardType.CHARACTER) ? "CharacterCard" : (topType == CardType.BUILDING ? "BuildingCard" : "EventCard");
        String fileName = "";

        if (topType == CardType.CHARACTER) {
            CharacterCard c = (CharacterCard) card;
            CharacterType ct = c.getCharacterType();
            int p = c.getPlayersNumber();
            switch (ct) {
                case HUNTER: fileName = "HUNTER_" + (((Hunter)c).hasMeal() ? "MEAL" : "NOMEAL") + "_PLAYER" + p; break;
                case SHAMAN: fileName = "SHAMAN_" + ((Shaman)c).getStars() + "_PLAYER" + p; break;
                case CONSTRUCTOR: fileName = "CONSTRUCTOR_DISCOUNT" + ((Constructor)c).getDiscountFood() + "_PP" + ((Constructor)c).getEndGamePrestige() + "_PLAYER" + p; break;
                case INVENTOR: fileName = "INVENTOR_" + ((Inventor)c).getIcon() + "_PLAYER" + p; break;
                default: fileName = ct + "_PLAYER" + p; break;
            }
        } else if (topType == CardType.BUILDING) {
            String cn = card.getClass().getSimpleName();
            fileName = cn.equals("DiscoutSustentance") ? (card.getEra() == Era.I ? "DiscountSustenanceForArtist" : "DiscountSustenanceForInventor") : cn;
        } else {
            EventCard e = (EventCard) card;
            switch (e.getEventCardType()) {
                case HUNT: fileName = "Hunt"; break;
                case RITUAL: fileName = "Ritual"; break;
                case SUSTENANCE: fileName = "Sustentance"; break;
                case PAINTINGS: fileName = (card.getEra() == Era.I) ? "Paintings" : "Painting"; break;
            }
        }
        return "/images/" + folderPrefix + "_Era_" + era + "/" + fileName + ".jpg";
    }
}