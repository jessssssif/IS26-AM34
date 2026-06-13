package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.shared.match.view.CardView;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.net.URL;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Static utility for resolving card/icon images from classpath resources.
 * All methods are pure functions — no JavaFX state, no model access.
 *
 * <p>Card images live under {@code /images/<KindFolder>_Era_<era>/} and are
 * named from the card's identity plus a few extra parameters (player count,
 * Inventor icon, Constructor discount, ...) encoded by
 * {@link #buildImageBaseName}; {@link #loadCardImage} tries a small set of
 * filename/suffix/extension variants until one resolves. Decoded
 * {@link Image}s are cached by URL in {@link #CACHE} since they are
 * immutable and reused across {@code ImageView}s as the board re-renders.
 */
class GameImageLoader {

    private GameImageLoader() {}

    // Images are immutable and reused across ImageViews; cache by URL so a
    // resource is decoded once, not on every refresh.
    private static final Map<String, Image> CACHE = new ConcurrentHashMap<>();

    /**
     * Returns the cached {@link Image} for {@code url}, decoding and caching
     * it on first use.
     */
    static Image image(URL url) {
        return CACHE.computeIfAbsent(url.toExternalForm(), Image::new);
    }

    /**
     * Resolves the artwork for {@code card}: builds the expected folder
     * ({@link #kindToFolder} + era) and filename stem
     * ({@link #buildImageBaseName}), then probes a handful of player-count
     * suffixes ({@code "", "_2", "_3", "_4", "_5"}) and extension casings
     * ({@code .jpg}/{@code .Jpg}/{@code .JPG}) until a classpath resource is
     * found.
     *
     * @param card the card to load artwork for, or {@code null}
     * @return the resolved {@link Image}, or {@code null} if {@code card} is
     *         {@code null} or no matching resource exists
     */
    static Image loadCardImage(CardView card) {

        if (card == null) return null;

        String folder   = kindToFolder(card.kind()) + "_Era_" + card.era();
        String baseName = buildImageBaseName(card);

        for (String suffix : new String[]{"", "_2", "_3", "_4", "_5"}) {
            for (String ext : new String[]{".jpg", ".Jpg", ".JPG"}) {
                URL url = GameImageLoader.class.getResource(
                        "/images/" + folder + "/" + baseName + suffix + ext);
                if (url != null) return image(url);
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

    /**
     * Maps a {@code BuildingCardType} enum name (and, for buildings whose
     * artwork varies by target, the {@code targetType} extra) to its
     * filename stem.
     *
     * @param enumName the building's identity name (e.g. {@code "HUNT_BOOST"})
     * @param extras   the card's extra parameters; only {@code "targetType"}
     *                 is consulted, for {@code DISCOUNT_SUSTENTANCE} and
     *                 {@code ENDING_CHARACTERS}
     * @return the filename stem, or {@code enumName} unchanged if not in the
     *         known mapping
     */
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

    /**
     * Loads a small icon by filename, first checking
     * {@code /images/Character_Icon/} and falling back to {@code /images/}.
     * The returned {@link ImageView} is pre-sized to {@code size} (height,
     * with aspect ratio preserved).
     *
     * @param filename resource filename (with extension)
     * @param size     fit height in pixels
     * @return a configured {@link ImageView}, or {@code null} if the
     *         resource cannot be found in either location
     */
    static ImageView loadIcon(String filename, double size) {
        URL url = GameImageLoader.class.getResource("/images/Character_Icon/" + filename);
        if (url == null) url = GameImageLoader.class.getResource("/images/" + filename);
        if (url == null) return null;
        ImageView iv = new ImageView(image(url));
        iv.setFitHeight(size);
        iv.setPreserveRatio(true);
        return iv;
    }

    /**
     * Maps a card {@code kind} ({@code "BUILDING"}, {@code "EVENT"}, or
     * anything else treated as a character) to its top-level image folder
     * name (without the {@code _Era_<n>} suffix).
     *
     * @param kind the card's kind, or {@code null}
     * @return {@code "BuildingCard"}, {@code "EventCard"}, or
     *         {@code "CharacterCard"} (the default, including for {@code null})
     */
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


    /** Loads a summary-overlay image from a classpath path; null if missing. */
    public static Image loadSummaryImage(String path) {
        URL url = GameImageLoader.class.getResource(path);
        if (url == null) return null;
        return image(url);
    }
}
