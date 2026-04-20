package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Set6CharactersTest {

    @Test
    void noFoodForPreExistingSetAtAcquisitionTime() {
        Player p = new Player("p", Color.RED);
        addFullSet(p);

        Set6Characters b = new Set6Characters(Era.I, CardType.BUILDING, BuildingName.SET6CHARACTER, 0, 5);
        p.addBuildingCard(b);

        assertEquals(0, p.getFood());
    }

    @Test
    void completingNewSetAfterAcquisitionGrantsFood() {
        Player p = new Player("p", Color.RED);
        Set6Characters b = new Set6Characters(Era.I, CardType.BUILDING, BuildingName.SET6CHARACTER, 0, 5);
        p.addBuildingCard(b);

        addFullSet(p);
        assertEquals(5, p.getFood());
    }

    @Test
    void twoSetsGrantFoodTwice() {
        Player p = new Player("p", Color.RED);
        Set6Characters b = new Set6Characters(Era.I, CardType.BUILDING, BuildingName.SET6CHARACTER, 0, 5);
        p.addBuildingCard(b);

        addFullSet(p);
        addFullSet(p);
        assertEquals(10, p.getFood());
    }

    @Test
    void partialSetDoesNotTriggerFood() {
        Player p = new Player("p", Color.RED);
        Set6Characters b = new Set6Characters(Era.I, CardType.BUILDING, BuildingName.SET6CHARACTER, 0, 5);
        p.addBuildingCard(b);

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
            super(Era.I, CardType.CHARACTER, type, 2);
        }
    }
}
