package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.shared.match.view.CardView;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;

import java.net.URL;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link GameImageLoader}: the static, side-effect-free helper
 * that resolves card/icon/board images from classpath resources and caches
 * decoded {@link Image} instances.
 *
 * <p>{@code GameImageLoader} is package-private, so this test lives in the
 * same {@code it.polimi.ingsw.client.view.gui.controller} package. The
 * JavaFX toolkit is started once via {@link Platform#startup} following the
 * same pattern as {@code GuiSceneControllerTest} (and is similarly skipped
 * via {@code -Dskip.gui.tests=true} on headless CI), since {@link Image}
 * decoding and {@link ImageView} construction need an initialized JavaFX
 * platform even though no {@code Stage}/{@code Scene} is shown.
 *
 * <p>Tests focus on the pure naming/lookup logic
 * ({@code buildImageBaseName}, {@code buildingImageName},
 * {@code eventImageName}, {@code kindToFolder}, {@code colorHex}) plus the
 * end-to-end {@code loadCardImage}/{@code loadIcon}/{@code image} caching
 * behaviour against the real resources shipped under
 * {@code src/main/resources/images}.
 */
@DisabledIfSystemProperty(named = "skip.gui.tests", matches = "true")
class GameImageLoaderTest {

    private static volatile boolean fxStarted = false;

    @BeforeAll
    static void initToolkit() throws InterruptedException {
        if (fxStarted) return;
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
            assertTrue(latch.await(5, TimeUnit.SECONDS), "JavaFX toolkit failed to start");
            fxStarted = true;
        } catch (IllegalStateException alreadyStarted) {
            fxStarted = true;
        }
    }

    // ── image(URL) caching ────────────────────────────────────────────────

    @Test
    void imageReturnsSameCachedInstanceForTheSameUrl() {
        URL url = GameImageLoader.class.getResource("/images/Totem/totem_red.png");
        assertNotNull(url, "fixture resource must exist");

        Image first = GameImageLoader.image(url);
        Image second = GameImageLoader.image(url);

        assertNotNull(first);
        assertSame(first, second, "the same URL must resolve to the same cached Image instance");
    }

    // ── loadCardImage: CHARACTER cards ──────────────────────────────────────

    @Test
    void loadCardImageResolvesHunterWithMealForTwoPlayers() {
        CardView card = new CardView("HUNTER", "CHARACTER", "I", null, null,
                Map.of("meal", "true", "playersNumber", "2"));

        Image image = GameImageLoader.loadCardImage(card);

        assertNotNull(image,
                "HUNTER_MEAL_PLAYER2.Jpg is shipped under CharacterCard_Era_I "
                        + "(loadCardImage must try the .Jpg extension variant)");
    }

    @Test
    void loadCardImageResolvesArtistForThreePlayers() {
        CardView card = new CardView("ARTIST", "CHARACTER", "I", null, null,
                Map.of("playersNumber", "3"));

        Image image = GameImageLoader.loadCardImage(card);

        assertNotNull(image, "ARTIST_PLAYER3.jpg is shipped under CharacterCard_Era_I");
    }

    @Test
    void loadCardImageReturnsNullForNullCard() {
        assertNull(GameImageLoader.loadCardImage(null));
    }

    @Test
    void loadCardImageReturnsNullWhenNoMatchingFileExists() {
        CardView card = new CardView("NONEXISTENT_CHARACTER", "CHARACTER", "I", null, null, Map.of());

        assertNull(GameImageLoader.loadCardImage(card),
                "an unknown card name with no matching resource must return null, not throw");
    }

    // ── loadCardImage: BUILDING / EVENT cards ────────────────────────────────

    @Test
    void loadCardImageResolvesBuildingCardByMappedName() {
        CardView card = new CardView("TOTEM_BONUS", "BUILDING", "I", null, null, Map.of());

        Image image = GameImageLoader.loadCardImage(card);

        assertNotNull(image, "TotemBonus.jpg is shipped under BuildingCard_Era_I");
    }

    @Test
    void loadCardImageResolvesEventCardByMappedName() {
        CardView card = new CardView("HUNT", "EVENT", "II", null, null, Map.of());

        Image image = GameImageLoader.loadCardImage(card);

        assertNotNull(image, "Hunt.jpg is shipped under EventCard_Era_II");
    }

    // ── buildImageBaseName: CHARACTER naming conventions ─────────────────────

    @Test
    void buildImageBaseNameDefaultsPlayersNumberToTwoWhenMissing() {
        CardView card = new CardView("ARTIST", "CHARACTER", "I", null, null, Map.of());

        assertEquals("ARTIST_PLAYER2", GameImageLoader.buildImageBaseName(card));
    }

    @Test
    void buildImageBaseNameEncodesHunterMealFlag() {
        CardView meal = new CardView("HUNTER", "CHARACTER", "I", null, null,
                Map.of("meal", "true", "playersNumber", "2"));
        CardView noMeal = new CardView("HUNTER", "CHARACTER", "I", null, null,
                Map.of("meal", "false", "playersNumber", "2"));

        assertEquals("HUNTER_MEAL_PLAYER2", GameImageLoader.buildImageBaseName(meal));
        assertEquals("HUNTER_NOMEAL_PLAYER2", GameImageLoader.buildImageBaseName(noMeal));
    }

    @Test
    void buildImageBaseNameEncodesConstructorDiscountAndEndGamePP() {
        CardView card = new CardView("CONSTRUCTOR", "CHARACTER", "I", null, null,
                Map.of("discount", "2", "endGamePP", "1", "playersNumber", "5"));

        assertEquals("CONSTRUCTOR_DISCOUNT2_PP1_PLAYER5", GameImageLoader.buildImageBaseName(card));
    }

    @Test
    void buildImageBaseNameEncodesShamanStars() {
        CardView card = new CardView("SHAMAN", "CHARACTER", "I", null, null,
                Map.of("stars", "3", "playersNumber", "4"));

        assertEquals("SHAMAN_3_PLAYER4", GameImageLoader.buildImageBaseName(card));
    }

    @Test
    void buildImageBaseNameEncodesInventorIconUppercased() {
        CardView card = new CardView("INVENTOR", "CHARACTER", "I", null, null,
                Map.of("icon", "weapon", "playersNumber", "2"));

        assertEquals("INVENTOR_WEAPON_PLAYER2", GameImageLoader.buildImageBaseName(card));
    }

    @Test
    void buildImageBaseNameFallsBackToNamePlusPlayerCountForUnknownCharacter() {
        CardView card = new CardView("MYSTERY", "CHARACTER", "I", null, null,
                Map.of("playersNumber", "3"));

        assertEquals("MYSTERY_PLAYER3", GameImageLoader.buildImageBaseName(card));
    }

    @Test
    void buildImageBaseNameDefaultsKindToCharacterWhenNull() {
        CardView card = new CardView("ARTIST", null, "I", null, null, Map.of());

        assertEquals("ARTIST_PLAYER2", GameImageLoader.buildImageBaseName(card));
    }

    // ── buildingImageName ───────────────────────────────────────────────────

    @Test
    void buildingImageNameMapsKnownEnumConstantsToCamelCaseFilenames() {
        assertEquals("TotemBonus", GameImageLoader.buildingImageName("TOTEM_BONUS", Map.of()));
        assertEquals("InvertorPair", GameImageLoader.buildingImageName("INVENTOR_PAIR", Map.of()));
        assertEquals("Set6Characters", GameImageLoader.buildingImageName("SET6CHARACTER", Map.of()));
        assertEquals("HuntBoost", GameImageLoader.buildingImageName("HUNT_BOOST", Map.of()));
        assertEquals("ExtraTurn", GameImageLoader.buildingImageName("EXTRA_TURN", Map.of()));
    }

    @Test
    void buildingImageNameUsesTargetTypeForDiscountSustentanceVariants() {
        assertEquals("DiscoutSustentanceForPicker",
                GameImageLoader.buildingImageName("DISCOUNT_SUSTENTANCE", Map.of("targetType", "PICKER")));
        assertEquals("DiscountSustenanceForInventor",
                GameImageLoader.buildingImageName("DISCOUNT_SUSTENTANCE", Map.of("targetType", "INVENTOR")));
        assertEquals("DiscountSustenanceForArtist",
                GameImageLoader.buildingImageName("DISCOUNT_SUSTENTANCE", Map.of("targetType", "PAINTER")));
    }

    @Test
    void buildingImageNameUsesTargetTypeForEndingCharactersVariants() {
        assertEquals("EndingCharactersForConstructor",
                GameImageLoader.buildingImageName("ENDING_CHARACTERS", Map.of("targetType", "CONSTRUCTOR")));
        assertEquals("EndingCharactersForArtist",
                GameImageLoader.buildingImageName("ENDING_CHARACTERS", Map.of("targetType", "ARTIST")));
        assertEquals("EndingCharactersForShaman",
                GameImageLoader.buildingImageName("ENDING_CHARACTERS", Map.of("targetType", "SHAMAN")));
        assertEquals("EndingCharactersForHunter",
                GameImageLoader.buildingImageName("ENDING_CHARACTERS", Map.of()),
                "missing targetType must fall back to the Hunter variant");
    }

    @Test
    void buildingImageNameFallsBackToTheRawEnumNameWhenUnmapped() {
        assertEquals("SOME_UNKNOWN_BUILDING",
                GameImageLoader.buildingImageName("SOME_UNKNOWN_BUILDING", Map.of()));
    }

    // ── eventImageName ──────────────────────────────────────────────────────

    @Test
    void eventImageNameMapsAllFourEventTypes() {
        assertEquals("Hunt", GameImageLoader.eventImageName("HUNT"));
        assertEquals("Ritual", GameImageLoader.eventImageName("RITUAL"));
        assertEquals("Paintings", GameImageLoader.eventImageName("PAINTINGS"));
        assertEquals("Sustentance", GameImageLoader.eventImageName("SUSTENANCE"));
    }

    @Test
    void eventImageNameFallsBackToRawNameForUnknownEvent() {
        assertEquals("MYSTERY_EVENT", GameImageLoader.eventImageName("MYSTERY_EVENT"));
    }

    // ── kindToFolder ────────────────────────────────────────────────────────

    @Test
    void kindToFolderMapsKnownKindsAndDefaultsToCharacterCard() {
        assertEquals("BuildingCard", GameImageLoader.kindToFolder("BUILDING"));
        assertEquals("EventCard", GameImageLoader.kindToFolder("EVENT"));
        assertEquals("CharacterCard", GameImageLoader.kindToFolder("CHARACTER"));
        assertEquals("CharacterCard", GameImageLoader.kindToFolder("anything-else"));
        assertEquals("CharacterCard", GameImageLoader.kindToFolder(null));
    }

    // ── colorHex ────────────────────────────────────────────────────────────

    @Test
    void colorHexMapsAllFiveGameColorsCaseInsensitively() {
        assertEquals("#e53935", GameImageLoader.colorHex("red"));
        assertEquals("#1e88e5", GameImageLoader.colorHex("BLUE"));
        assertEquals("#616161", GameImageLoader.colorHex("Black"));
        assertEquals("#f9a825", GameImageLoader.colorHex("yellow"));
        assertEquals("#e0e0e0", GameImageLoader.colorHex("white"));
    }

    @Test
    void colorHexFallsBackToGreyForNullOrUnknownColor() {
        assertEquals("#888888", GameImageLoader.colorHex(null));
        assertEquals("#888888", GameImageLoader.colorHex("not-a-color"));
    }

    // ── loadIcon ────────────────────────────────────────────────────────────

    @Test
    void loadIconResolvesFromCharacterIconFolder() {
        ImageView iv = GameImageLoader.loadIcon("icon_hunter.png", 32);

        assertNotNull(iv, "icon_hunter.png is shipped under Character_Icon");
        assertEquals(32, iv.getFitHeight());
        assertTrue(iv.isPreserveRatio());
    }

    @Test
    void loadIconReturnsNullForUnknownFilename() {
        assertNull(GameImageLoader.loadIcon("does_not_exist.png", 32));
    }

    // ── loadSummaryImage ──────────────────────────────────────────────────

    @Test
    void loadSummaryImageResolvesExistingResource() {
        Image image = GameImageLoader.loadSummaryImage("/images/Totem/totem_blue.png");

        assertNotNull(image);
    }

    @Test
    void loadSummaryImageReturnsNullForMissingResource() {
        assertNull(GameImageLoader.loadSummaryImage("/images/does/not/exist.png"));
    }
}
