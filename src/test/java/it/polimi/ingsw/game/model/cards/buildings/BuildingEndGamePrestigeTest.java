package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BuildingEndGamePrestigeTest {

    @Test
    void setEndingPointsAlwaysGives25PP() {
        Player p = new Player("p", Color.RED);
        SetEndingPoints b = new SetEndingPoints(Era.I, CardType.BUILDING, BuildingName.SET_ENDING_POINTS, 0);
        assertEquals(25, b.calculateEndGamePrestige(p));
    }

    @Test
    void endingCharactersScoresPPPerMatchingType() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 0));
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 0));

        EndingCharacters b = new EndingCharacters(Era.I, CardType.BUILDING, BuildingName.ENDING_CHARACTERS, 0,
                3, CharacterCard::isConstructor, "CONSTRUCTOR");
        assertEquals(6, b.calculateEndGamePrestige(p));
    }

    @Test
    void endingCharactersReturnsZeroWhenNoMatchingType() {
        Player p = new Player("p", Color.RED);
        EndingCharacters b = new EndingCharacters(Era.I, CardType.BUILDING, BuildingName.ENDING_CHARACTERS, 0,
                5, CharacterCard::isHunter, "HUNTER");
        assertEquals(0, b.calculateEndGamePrestige(p));
    }

    @Test
    void endingBoostSumsConstructorEndGamePP() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 3));
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 4));

        EndingBoost b = new EndingBoost(Era.I, CardType.BUILDING, BuildingName.ENDING_BOOST, 0);
        assertEquals(7, b.calculateEndGamePrestige(p));
    }

    @Test
    void endingBoostIsZeroWithNoConstructors() {
        Player p = new Player("p", Color.RED);
        EndingBoost b = new EndingBoost(Era.I, CardType.BUILDING, BuildingName.ENDING_BOOST, 0);
        assertEquals(0, b.calculateEndGamePrestige(p));
    }

    @Test
    void ritualShieldReturnsTrue() {
        RitualShield b = new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 0);
        assertTrue(b.isRitualShield());
    }

    @Test
    void genericBuildingIsNotARitualShield() {
        SetEndingPoints b = new SetEndingPoints(Era.I, CardType.BUILDING, BuildingName.SET_ENDING_POINTS, 0);
        assertFalse(b.isRitualShield());
    }

    @Test
    void ritualBoostDoublesPrestigeOnlySoleWinner() {
        RitualBoost b = new RitualBoost(Era.I, CardType.BUILDING, BuildingName.RITUAL_BOOST, 0);
        assertEquals(6, b.applyRitualBoost(3, true));
        assertEquals(3, b.applyRitualBoost(3, false));
    }

    @Test
    void DiscountSustentanceCountsTargetTypeOnly() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 0));
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 0));

        DiscountSustentance b = new DiscountSustentance(Era.I, CardType.BUILDING, BuildingName.DISCOUNT_SUSTENTANCE, 0,
                CharacterCard::isConstructor);
        assertEquals(2, b.getSustentanceDiscount(p.getCharacterDeque()));
    }
}
