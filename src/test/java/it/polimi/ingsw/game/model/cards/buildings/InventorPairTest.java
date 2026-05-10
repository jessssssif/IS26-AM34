package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.character.Inventor;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InventorPairTest {

    @Test
    void completingPairAfterAcquisitionGrantsFood() {
        Player p = new Player("p", Color.RED);
        InventorPair b = new InventorPair(Era.I, CardType.BUILDING, BuildingName.INVENTOR_PAIR, 0, 3);
        p.addBuildingCard(b);

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        assertEquals(0, p.getFood());

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        assertEquals(3, p.getFood());
    }

    @Test
    void differentIconsDoNotFormPair() {
        Player p = new Player("p", Color.RED);
        InventorPair b = new InventorPair(Era.I, CardType.BUILDING, BuildingName.INVENTOR_PAIR, 0, 3);
        p.addBuildingCard(b);

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.DOLL));
        assertEquals(0, p.getFood());
    }

    @Test
    void preExistingPairNotRewardedAtAcquisition() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));

        InventorPair b = new InventorPair(Era.I, CardType.BUILDING, BuildingName.INVENTOR_PAIR, 0, 3);
        p.addBuildingCard(b);
        assertEquals(0, p.getFood());
    }

    @Test
    void thirdInventorWithSameIconDoesNotTriggerSecondPair() {
        Player p = new Player("p", Color.RED);
        InventorPair b = new InventorPair(Era.I, CardType.BUILDING, BuildingName.INVENTOR_PAIR, 0, 3);
        p.addBuildingCard(b);

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BREAD));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BREAD));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BREAD));
        assertEquals(3, p.getFood());
    }
}
