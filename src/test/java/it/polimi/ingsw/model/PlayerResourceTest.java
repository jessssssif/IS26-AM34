package it.polimi.ingsw.model;

import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.cards.character.Shaman;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerResourceTest {

    // ── Food ─────────────────────────────────────────────────────────────────

    @Test
    void removeFoodClampsAtZero() {
        Player p = new Player("p", Color.RED);
        p.addFood(3);
        p.removeFood(10); // remove more than available
        assertEquals(0, p.getFood());
    }

    @Test
    void addFoodAccumulates() {
        Player p = new Player("p", Color.RED);
        p.addFood(2);
        p.addFood(3);
        assertEquals(5, p.getFood());
    }

    // ── Prestige ─────────────────────────────────────────────────────────────

    @Test
    void prestigeCanGoNegative() {
        Player p = new Player("p", Color.RED);
        p.removePrestige(5);
        assertEquals(-5, p.getPrestige());
    }

    @Test
    void addAndRemovePrestigeAreSymmetric() {
        Player p = new Player("p", Color.RED);
        p.addPrestige(10);
        p.removePrestige(4);
        assertEquals(6, p.getPrestige());
    }

    // ── Hunter meal bonus ─────────────────────────────────────────────────────

    @Test
    void hunterWithMealIconGrantsFoodPerHunterInTribe() {
        Player p = new Player("p", Color.BLUE);
        // Add 2 plain Hunters first
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        // Add 1 Hunter with meal icon — triggers bonus for all 3 hunters
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, true));

        // triggerHunterMealBonus is called inside activateOnPickEffect
        assertEquals(3, p.getFood()); // 3 hunters × 1 food
    }

    @Test
    void hunterWithoutMealIconGivesNoFood() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        assertEquals(0, p.getFood());
    }

    // ── Shaman stars ─────────────────────────────────────────────────────────

    @Test
    void countShamanStarsSumsAllShamansInTribe() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 2));
        p.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 3));
        assertEquals(5, p.countShamanStars());
    }

    @Test
    void countShamanStarsIsZeroWithNoShamans() {
        Player p = new Player("p", Color.RED);
        assertEquals(0, p.countShamanStars());
    }

    // ── countCharactersByType ────────────────────────────────────────────────

    @Test
    void countCharactersByTypeCountsOnlyMatchingType() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 1));

        assertEquals(2, p.countCharactersByType(CharacterType.HUNTER));
        assertEquals(1, p.countCharactersByType(CharacterType.SHAMAN));
        assertEquals(0, p.countCharactersByType(CharacterType.ARTIST));
    }
}
