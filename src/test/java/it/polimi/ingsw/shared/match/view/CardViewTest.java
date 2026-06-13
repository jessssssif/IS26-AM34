package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Covers {@link CardView} construction, record equality and the
 * {@link CardView#prettyFormat()} CLI rendering, including its
 * null-tolerant branches for {@code era}, {@code food}, {@code prestige}
 * and {@code extras}.
 */
class CardViewTest {

    @Test
    void recordStoresAllFieldsAndExposesThemViaAccessors() {
        Map<String, String> extras = Map.of("meal", "true");
        CardView card = new CardView("HUNTER", "CHARACTER", "I", 2, 3, extras);

        assertEquals("HUNTER", card.name());
        assertEquals("CHARACTER", card.kind());
        assertEquals("I", card.era());
        assertEquals(2, card.food());
        assertEquals(3, card.prestige());
        assertEquals(extras, card.extras());
    }

    @Test
    void recordsWithSameValuesAreEqualAndShareHashCode() {
        Map<String, String> extras = Map.of("cost", "2");
        CardView a = new CardView("WALL", "BUILDING", "II", null, null, extras);
        CardView b = new CardView("WALL", "BUILDING", "II", null, null, extras);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void prettyFormatIncludesEraFoodPrestigeAndExtras() {
        Map<String, String> extras = new LinkedHashMap<>();
        extras.put("playersNumber", "4");
        extras.put("meal", "true");
        CardView card = new CardView("HUNTER", "CHARACTER", "I", 2, 3, extras);

        String formatted = card.prettyFormat();

        assertEquals("HUNTER (CHARACTER, era I, food=2, PP=3, playersNumber=4, meal=true)", formatted);
    }

    @Test
    void prettyFormatHandlesNullNameKindEraFoodPrestigeAndExtras() {
        CardView card = new CardView(null, null, null, null, null, null);

        String formatted = card.prettyFormat();

        assertEquals("? (?)", formatted);
    }

    @Test
    void prettyFormatOmitsAbsentEraFoodAndPrestigeButKeepsExtras() {
        CardView card = new CardView("RITUAL", "EVENT", null, null, null, Map.of("prestigeMajority", "7"));

        String formatted = card.prettyFormat();

        assertTrue(formatted.startsWith("RITUAL (EVENT"));
        assertTrue(formatted.contains("prestigeMajority=7"));
        assertTrue(formatted.endsWith(")"));
    }
}
