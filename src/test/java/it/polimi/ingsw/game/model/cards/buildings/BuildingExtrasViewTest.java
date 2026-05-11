package it.polimi.ingsw.game.model.cards.buildings;


import it.polimi.ingsw.shared.match.view.CardViewBuilder;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.shared.match.view.CardView;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that each Building subclass exposes the correct
 * {@link CardView} extras: {@code cost} is always present,
 * {@code basePrestige} is present iff non-zero, and per-subclass
 * fields ({@code foodPerSet}, {@code foodPerPair},
 * {@code prestigePerCharacter}, {@code targetType}) appear when
 * applicable.
 */
class BuildingExtrasViewTest {

    @Test
    void totemBonusExposesOnlyCost() {
        BuildingCard b = new TotemBonus(Era.I, CardType.BUILDING, BuildingName.TOTEM_BONUS, 2);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();

        assertEquals("BUILDING", CardViewBuilder.fromCard(b).kind());
        assertEquals("TOTEM_BONUS", CardViewBuilder.fromCard(b).name());
        assertEquals("I", CardViewBuilder.fromCard(b).era());
        assertEquals("2", extras.get("cost"));
        assertFalse(extras.containsKey("basePrestige"),
                "basePrestige=0 must not appear in extras");
    }

    @Test
    void totemBonusExposesBasePrestigeWhenNonZero() {
        BuildingCard b = new TotemBonus(Era.I, CardType.BUILDING, BuildingName.TOTEM_BONUS, 2, 4);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("4", extras.get("basePrestige"));
    }

    @Test
    void set6CharactersExposesFoodPerSet() {
        BuildingCard b = new Set6Characters(Era.I, CardType.BUILDING, BuildingName.SET6CHARACTER, 3, 5);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("3", extras.get("cost"));
        assertEquals("5", extras.get("foodPerSet"));
    }

    @Test
    void invertorPairExposesFoodPerPair() {
        BuildingCard b = new InventorPair(Era.I, CardType.BUILDING, BuildingName.INVENTOR_PAIR, 2, 3);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("2", extras.get("cost"));
        assertEquals("3", extras.get("foodPerPair"));
    }

    @Test
    void endingCharactersExposesPerCharacterPPAndTargetType() {
        BuildingCard b = new EndingCharacters(Era.III, CardType.BUILDING,
                BuildingName.ENDING_CHARACTERS, 4,
                3, CharacterCard::isHunter, "HUNTER", 8);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();

        assertEquals("4", extras.get("cost"));
        assertEquals("8", extras.get("basePrestige"));
        assertEquals("3", extras.get("prestigePerCharacter"));
        assertEquals("HUNTER", extras.get("targetType"));
    }

    @Test
    void discountSustentanceExposesTargetType() {
        BuildingCard b = new DiscountSustentance(Era.I, CardType.BUILDING,
                BuildingName.DISCOUNT_SUSTENTANCE, 2,
                CharacterCard::isArtist, "ARTIST");
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("ARTIST", extras.get("targetType"));
    }

    @Test
    void discountSustentanceWithoutTargetTypeOmitsExtra() {
        // Legacy 5-arg constructor — used by tests that don't carry the targetType label.
        BuildingCard b = new DiscountSustentance(Era.I, CardType.BUILDING,
                BuildingName.DISCOUNT_SUSTENTANCE, 2,
                CharacterCard::isArtist);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertFalse(extras.containsKey("targetType"));
    }

    @Test
    void setEndingPointsExposesBasePrestige() {
        BuildingCard b = new SetEndingPoints(Era.III, CardType.BUILDING,
                BuildingName.SET_ENDING_POINTS, 6, 25);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("25", extras.get("basePrestige"));
    }

    @Test
    void buildingViewHasNoTopLevelFoodOrPrestige() {
        // Per BuildingCard javadoc: top-level food/prestige are intentionally null
        BuildingCard b = new Set6Characters(Era.I, CardType.BUILDING,
                BuildingName.SET6CHARACTER, 3, 5, 2);
        CardView view = CardViewBuilder.fromCard(b);
        assertNull(view.food());
        assertNull(view.prestige());
    }
}
