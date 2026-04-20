package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InventorCardTest {
    @Test
    void singleInventorSingleIconScoresOne() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));
        // 1 inventor × 1 distinct icon = 1 PP
        assertEquals(1, p.calculateEndGamePrestige());
    }

    @Test
    void twoInventorsSameIconScoresTwo() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));
        // 2 inventors × 1 distinct icon = 2 PP
        assertEquals(2, p.calculateEndGamePrestige());
    }

    @Test
    void twoInventorsDifferentIconsScoresFour() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.DOLL));
        // 2 inventors × 2 distinct icons = 4 PP
        assertEquals(4, p.calculateEndGamePrestige());
    }

    @Test
    void threeInventorsTwoDistinctIconsScoresNine() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.DOLL));
        // 3 inventors × 2 distinct icons = 6 PP
        assertEquals(6, p.calculateEndGamePrestige());
    }

    @Test
    void noInventorsScoresZero() {
        Player p = new Player("p", Color.RED);
        assertEquals(0, p.calculateEndGamePrestige());
    }

    @Test
    void inventorIconGetterPreservesValue() {
        Inventor inv = new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.DOLL);
        assertEquals(InventorIcon.DOLL, inv.getIcon());
    }
}
