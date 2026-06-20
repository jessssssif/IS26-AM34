package it.polimi.ingsw.game.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.buildings.*;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link BuildingFactory} correctly reads the
 * {@code basePrestige} field from JSON and propagates it to the
 * resulting {@link BuildingCard}, defaulting to {@code 0} when the
 * field is absent. Also covers the special case for
 * {@link SetEndingPoints}, whose legacy 4-arg constructor falls back to
 * the {@code ConfigLoader} default of 25 when {@code basePrestige} is
 * not in the JSON.
 */
class BuildingFactoryBasePrestigeTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static JsonNode parse(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void buildingWithoutBasePPDefaultsToZero() {
        JsonNode node = parse("{ \"name\": \"TOTEM_BONUS\", \"era\": \"I\", \"cost\": 2 }");
        BuildingCard b = BuildingFactory.create(BuildingCardType.TOTEM_BONUS, Era.I, node);
        assertEquals(0, b.getBasePrestige());
        assertInstanceOf(TotemBonus.class, b);
    }

    @Test
    void buildingWithBasePrestigeJsonHonoursValue() {
        JsonNode node = parse("{ \"name\": \"TOTEM_BONUS\", \"era\": \"I\", \"cost\": 2, \"basePrestige\": 4 }");
        BuildingCard b = BuildingFactory.create(BuildingCardType.TOTEM_BONUS, Era.I, node);
        assertEquals(4, b.getBasePrestige());
    }

    @Test
    void endingCharsJsonHasExpectedBasePP() {
        // Mirrors the actual entry in buildings.json (rule example: basePrestige=8, ppPerCharacter=3)
        JsonNode node = parse(
            "{ \"name\": \"ENDING_CHARACTERS\", \"era\": \"III\", \"cost\": 4, " +
            "  \"targetType\": \"HUNTER\", \"ppPerCharacter\": 3, \"basePrestige\": 8 }");
        BuildingCard b = BuildingFactory.create(BuildingCardType.ENDING_CHARACTERS, Era.III, node);
        assertEquals(8, b.getBasePrestige());
        assertInstanceOf(EndingCharacters.class, b);
        EndingCharacters ec = (EndingCharacters) b;
        assertEquals("HUNTER", ec.getTargetType());
        assertEquals(3, ec.getPrestigePerCharacter());
    }

    @Test
    void explicitBasePrestigeWins() {
        JsonNode node = parse(
            "{ \"name\": \"SET_ENDING_POINTS\", \"era\": \"III\", \"cost\": 6, \"basePrestige\": 25 }");
        BuildingCard b = BuildingFactory.create(BuildingCardType.SET_ENDING_POINTS, Era.III, node);
        assertEquals(25, b.getBasePrestige());
    }

    @Test
    void missingBasePrestigeFallsBackToConfig() {
        // When basePrestige is missing the factory uses the legacy 4-arg
        // constructor — which reads the value from ConfigLoader (defaulting to 25).
        JsonNode node = parse(
            "{ \"name\": \"SET_ENDING_POINTS\", \"era\": \"III\", \"cost\": 6 }");
        BuildingCard b = BuildingFactory.create(BuildingCardType.SET_ENDING_POINTS, Era.III, node);
        assertEquals(25, b.getBasePrestige());
    }

    @Test
    void discountSustentanceCarriesTargetType() {
        JsonNode node = parse(
            "{ \"name\": \"DISCOUNT_SUSTENTANCE\", \"era\": \"I\", \"cost\": 2, " +
            "  \"targetType\": \"ARTIST\", \"basePrestige\": 1 }");
        BuildingCard b = BuildingFactory.create(BuildingCardType.DISCOUNT_SUSTENTANCE, Era.I, node);
        assertInstanceOf(DiscountSustentance.class, b);
        assertEquals(1, b.getBasePrestige());
        assertEquals("ARTIST", ((DiscountSustentance) b).getTargetType());
    }
}
