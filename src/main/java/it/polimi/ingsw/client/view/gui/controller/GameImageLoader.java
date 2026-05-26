package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.shared.match.view.CardView;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.net.URL;
import java.util.Map;

/**
 * Static utility for resolving card/icon images from classpath resources.
 * All methods are pure functions — no JavaFX state, no model access.
 */
class GameImageLoader {

    private GameImageLoader() {}

    //Fornendo i dati di una carta, cerca il file immagine corrispondente nella resources
    static Image loadCardImage(CardView card) {

        if (card == null) return null;

        String folder   = kindToFolder(card.kind()) + "_Era_" + card.era();
        String baseName = buildImageBaseName(card);

        for (String suffix : new String[]{"", "_2", "_3", "_4", "_5"}) {
            for (String ext : new String[]{".jpg", ".Jpg", ".JPG"}) {
                URL url = GameImageLoader.class.getResource(
                        "/images/" + folder + "/" + baseName + suffix + ext);
                if (url != null) return new Image(url.toExternalForm());
            }
        }
        return null;
    }

    /**
     * Reconstructs the image filename stem from CardView data.
     *
     * <p>CHARACTER cards encode parameters in the filename (e.g. HUNTER_MEAL_PLAYER2).
     */
    static String buildImageBaseName(CardView card) {
        Map<String, String> extras = card.extras() != null ? card.extras() : Map.of();
        String kind = card.kind() != null ? card.kind().toUpperCase() : "CHARACTER";

        if ("BUILDING".equals(kind)) return buildingImageName(card.name(), extras);
        if ("EVENT".equals(kind))    return eventImageName(card.name());

        // CHARACTER
        String n = extras.getOrDefault("playersNumber", "2");
        return switch (card.name().toUpperCase()) {
            case "HUNTER" -> {
                String meal = "true".equalsIgnoreCase(extras.get("meal")) ? "MEAL" : "NOMEAL";
                yield "HUNTER_" + meal + "_PLAYER" + n;
            }
            case "CONSTRUCTOR" -> {
                String d  = extras.getOrDefault("discount",  "1");
                String pp = extras.getOrDefault("endGamePP", "0");
                yield "CONSTRUCTOR_DISCOUNT" + d + "_PP" + pp + "_PLAYER" + n;
            }
            case "ARTIST"   -> "ARTIST_PLAYER"   + n;
            case "PICKER"   -> "PICKER_PLAYER"    + n;
            case "SHAMAN"   -> {
                String stars = extras.getOrDefault("stars", "1");
                yield "SHAMAN_" + stars + "_PLAYER" + n;
            }
            case "INVENTOR" -> {
                String icon = extras.getOrDefault("icon", "BOWL").toUpperCase();
                yield "INVENTOR_" + icon + "_PLAYER" + n;
            }
            default -> card.name() + "_PLAYER" + n;
        };
    }

    static String buildingImageName(String enumName, Map<String, String> extras) {
        String targetType = extras.getOrDefault("targetType", "").toUpperCase();
        return switch (enumName.toUpperCase()) {
            case "TOTEM_BONUS"          -> "TotemBonus";
            case "INVENTOR_PAIR"        -> "InvertorPair";
            case "SET6CHARACTER"        -> "Set6Characters";
            case "HUNT_BOOST"           -> "HuntBoost";
            case "PAINTING_BOOST"       -> "PaintingBoost";
            case "RITUAL_BOOST"         -> "RitualBoost";
            case "RITUAL_SHIELD"        -> "RitualShield";
            case "ENDING6CHARACTER"     -> "Ending6Character";
            case "ENDING_BOOST"         -> "EndingBoost";
            case "EXTRA_TURN"           -> "ExtraTurn";
            case "SET_ENDING_POINTS"    -> "SetEndingPoints";
            case "SHAMAN_DOMINANCE"     -> "ShamanDominance";
            case "DISCOUNT_SUSTENTANCE" -> switch (targetType) {
                case "PICKER"   -> "DiscoutSustentanceForPicker";
                case "INVENTOR" -> "DiscountSustenanceForInventor";
                default         -> "DiscountSustenanceForArtist";
            };
            case "ENDING_CHARACTERS"    -> switch (targetType) {
                case "BUILDER"  -> "EndingCharactersForBuilder";
                case "HUNTER"   -> "EndingCharactersForHunter";
                case "INVENTOR" -> "EndingCharactersForInventor";
                case "PAINTER"  -> "EndingCharactersForPainter";
                case "PICKER"   -> "EndingCharactersForPicker";
                case "SHAMAN"   -> "EndingCharactersForShaman";
                default         -> "EndingCharactersForHunter";
            };
            default -> enumName;
        };
    }

    /**
     * EventCardType enum (SNAKE_CASE) → actual CamelCase filename stem.
     * The same filename is used across all eras (Era I/II/III all use
     * "Paintings.jpg"); only the folder changes.
     */
    static String eventImageName(String enumName) {
        return switch (enumName.toUpperCase()) {
            case "HUNT"       -> "Hunt";
            case "RITUAL"     -> "Ritual";
            case "PAINTINGS"  -> "Paintings";
            case "SUSTENANCE" -> "Sustentance";
            default           -> enumName;
        };
    }

    static ImageView loadIcon(String filename, double size) {
        URL url = GameImageLoader.class.getResource("/images/Character_Icon/" + filename);
        if (url == null) url = GameImageLoader.class.getResource("/images/" + filename);
        if (url == null) return null;
        ImageView iv = new ImageView(new Image(url.toExternalForm()));
        iv.setFitHeight(size);
        iv.setPreserveRatio(true);
        return iv;
    }

    static String kindToFolder(String kind) {
        if (kind == null) return "CharacterCard";
        return switch (kind.toUpperCase()) {
            case "BUILDING" -> "BuildingCard";
            case "EVENT"    -> "EventCard";
            default         -> "CharacterCard";
        };
    }

    /** Maps a color name string to a CSS hex colour for border highlights. */
    static String colorHex(String color) {
        if (color == null) return "#888888";
        return switch (color.toUpperCase()) {
            case "RED"    -> "#e53935";
            case "BLUE"   -> "#1e88e5";
            case "BLACK"  -> "#616161";
            case "YELLOW" -> "#f9a825";
            case "WHITE"  -> "#e0e0e0";
            default       -> "#888888";
        };
    }


    /**
     * Loads an image used in the summary overlay from the specified resource path.
     * <p>
     * The image is retrieved using the class loader and converted into a JavaFX
     * {@link Image} object.
     *
     * @param path the relative path of the image resource
     * @param fitWidth the target width for displaying the image
     *                 (used externally for layout purposes)
     * @return the loaded {@link Image}, or {@code null} if the resource cannot be found
     */

    public static Image loadSummaryImage (String path, double fitWidth){
        URL url = GameImageLoader.class.getResource(path);
        if (url == null) return null;new Image(url.toExternalForm());
        return new Image(url.toExternalForm());
    }
}
