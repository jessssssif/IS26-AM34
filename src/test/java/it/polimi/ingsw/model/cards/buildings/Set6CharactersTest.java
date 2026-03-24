package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Set6CharactersTest {

    @Test
    void noFoodForPreExistingSetAtAcquisitionTime() {
        Player p = new Player("p", Color.RED);
        addFullSet(p);

        Set6Characters b = new Set6Characters(Era.I, 5, 0);
        p.addBuildingCard(b); // pre-existing set must NOT trigger reward

        assertEquals(0, p.getFood());
    }

    @Test
    void completingNewSetAfterAcquisitionGrantsFood() {
        Player p = new Player("p", Color.RED);
        Set6Characters b = new Set6Characters(Era.I, 5, 0);
        p.addBuildingCard(b);

        addFullSet(p); // complete one set post-acquisition
        assertEquals(5, p.getFood());
    }

    @Test
    void twoSetsGrantFoodTwice() {
        Player p = new Player("p", Color.RED);
        Set6Characters b = new Set6Characters(Era.I, 5, 0);
        p.addBuildingCard(b);

        addFullSet(p);
        addFullSet(p);
        assertEquals(10, p.getFood());
    }

    @Test
    void partialSetDoesNotTriggerFood() {
        Player p = new Player("p", Color.RED);
        Set6Characters b = new Set6Characters(Era.I, 5, 0);
        p.addBuildingCard(b);

        // Only 5 of 6 types
        for (CharacterType t : new CharacterType[]{
            CharacterType.HUNTER, CharacterType.SHAMAN, CharacterType.ARTIST,
            CharacterType.CONSTRUCTOR, CharacterType.INVENTOR}) {
            p.addCharacterCard(new TestCharacter(t));
        }
        assertEquals(0, p.getFood());
    }

    private static void addFullSet(Player p) {
        for (CharacterType t : CharacterType.values()) {
            p.addCharacterCard(new TestCharacter(t));
        }
    }

    private static final class TestCharacter extends CharacterCard {
        TestCharacter(CharacterType type) {
            super(CardType.CHARACTER, Era.I, type, 2);
        }
    }
}
