package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.character.Inventor;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InvertorPairTest {

    @Test
    void completingPairAfterAcquisitionGrantsFood() {
        Player p = new Player("p", Color.RED);
        InvertorPair b = new InvertorPair(CardType.BUILDING, Era.I, BuildingName.INVENTOR_PAIR, 3, 0);
        p.addBuildingCard(b);

        p.addCharacterCard(new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        assertEquals(0, p.getFood()); // first of icon — no pair yet

        p.addCharacterCard(new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        assertEquals(3, p.getFood()); // pair complete
    }

    @Test
    void differentIconsDoNotFormPair() {
        Player p = new Player("p", Color.RED);
        InvertorPair b = new InvertorPair(CardType.BUILDING, Era.I, BuildingName.INVENTOR_PAIR, 3, 0);
        p.addBuildingCard(b);

        p.addCharacterCard(new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        p.addCharacterCard(new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.DOLL));
        assertEquals(0, p.getFood()); // different icons — no pair
    }

    @Test
    void preExistingPairNotRewardedAtAcquisition() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.BOWL));
        p.addCharacterCard(new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.BOWL));

        InvertorPair b = new InvertorPair(CardType.BUILDING, Era.I, BuildingName.INVENTOR_PAIR, 3, 0);
        p.addBuildingCard(b); // pair already existed — must not reward
        assertEquals(0, p.getFood());
    }

    @Test
    void thirdInventorWithSameIconDoesNotTriggerSecondPair() {
        Player p = new Player("p", Color.RED);
        InvertorPair b = new InvertorPair(CardType.BUILDING, Era.I, BuildingName.INVENTOR_PAIR, 3, 0);
        p.addBuildingCard(b);

        p.addCharacterCard(new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.BREAD));
        p.addCharacterCard(new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.BREAD)); // pair
        p.addCharacterCard(new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.BREAD)); // odd — no new pair
        assertEquals(3, p.getFood());
    }
}
