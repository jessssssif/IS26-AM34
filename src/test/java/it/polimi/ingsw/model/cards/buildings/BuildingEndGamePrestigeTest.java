package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.character.Constructor;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BuildingEndGamePrestigeTest {

    // ── SetEndingPoints ───────────────────────────────────────────────────────

    @Test
    void setEndingPointsAlwaysGives25PP() {
        Player p = new Player("p", Color.RED);
        SetEndingPoints b = new SetEndingPoints(CardType.BUILDING, Era.I, BuildingName.SET_ENDING_POINTS, 0);
        assertEquals(25, b.calculateEndGamePrestige(p));
    }

    // ── EndingCharacters ──────────────────────────────────────────────────────

    @Test
    void endingCharactersScoresPPPerMatchingType() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 0, 0));
        p.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 0, 0));

        EndingCharacters b = new EndingCharacters(
                CardType.BUILDING, Era.I, BuildingName.ENDING_CHARACTERS, 0,
                CharacterType.CONSTRUCTOR, 3);
        assertEquals(6, b.calculateEndGamePrestige(p)); // 2 constructors × 3 PP
    }

    @Test
    void endingCharactersReturnsZeroWhenNoMatchingType() {
        Player p = new Player("p", Color.RED);
        EndingCharacters b = new EndingCharacters(
                CardType.BUILDING, Era.I, BuildingName.ENDING_CHARACTERS, 0,
                CharacterType.HUNTER, 5);
        assertEquals(0, b.calculateEndGamePrestige(p));
    }

    // ── EndingBoost ───────────────────────────────────────────────────────────

    @Test
    void endingBoostSumsConstructorEndGamePP() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 0, 3));
        p.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 0, 4));

        EndingBoost b = new EndingBoost(CardType.BUILDING, Era.I, BuildingName.ENDING_BOOST, 0);
        // EndingBoost sums getEndGamePrestige() of all character cards (returns 0 for non-Constructors)
        assertEquals(7, b.calculateEndGamePrestige(p)); // 3 + 4
    }

    @Test
    void endingBoostIsZeroWithNoConstructors() {
        Player p = new Player("p", Color.RED);
        EndingBoost b = new EndingBoost(CardType.BUILDING, Era.I, BuildingName.ENDING_BOOST, 0);
        assertEquals(0, b.calculateEndGamePrestige(p));
    }

    // ── RitualShield ──────────────────────────────────────────────────────────

    @Test
    void ritualShieldReturnsTrue() {
        RitualShield b = new RitualShield(CardType.BUILDING, Era.I, BuildingName.RITUAL_SHIELD, 0);
        assertTrue(b.isRitualShield());
    }

    @Test
    void genericBuildingIsNotARitualShield() {
        SetEndingPoints b = new SetEndingPoints(CardType.BUILDING, Era.I, BuildingName.SET_ENDING_POINTS, 0);
        assertFalse(b.isRitualShield());
    }

    // ── RitualBoost ───────────────────────────────────────────────────────────

    @Test
    void ritualBoostDoublesPrestigeOnlySoleWinner() {
        RitualBoost b = new RitualBoost(CardType.BUILDING, Era.I, BuildingName.RITUAL_BOOST, 0);
        assertEquals(6, b.applyRitualBoost(3, true));  // sole winner → double
        assertEquals(3, b.applyRitualBoost(3, false)); // shared win → no double
    }

    // ── DiscoutSustentance ────────────────────────────────────────────────────

    @Test
    void discoutSustentanceCountsTargetTypeOnly() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 0, 0));
        p.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 0, 0));

        DiscoutSustentance b = new DiscoutSustentance(
                CardType.BUILDING, Era.I, BuildingName.DISCOUNT_SUSTENTANCE, 0,
                CharacterType.CONSTRUCTOR);
        assertEquals(2, b.getSustentanceDiscount(p.getCharacterDeque()));
    }
}
