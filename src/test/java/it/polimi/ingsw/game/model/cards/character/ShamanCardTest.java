package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.buildings.ShamanDominance;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShamanCardTest {
    @Test
    void starsGetterReturnsCorrectValue() {
        Shaman s1 = new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1);
        Shaman s2 = new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 2);
        Shaman s3 = new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3);
        assertEquals(1, s1.getStars());
        assertEquals(2, s2.getStars());
        assertEquals(3, s3.getStars());
    }

    @Test
    void countShamanStarsAccumulatesMultipleShamans() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));
        p.addCharacterCard(new Shaman(Era.II, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3));
        assertEquals(4, p.countShamanStars());
    }

    @Test
    void shamanDominanceBuildingAddsThreeBonusStars() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));
        p.addBuildingCard(new ShamanDominance(Era.I, CardType.BUILDING, BuildingCardType.SHAMAN_DOMINANCE, 0));
        // 1 star from shaman + 3 bonus from building = 4
        assertEquals(4, p.countShamanStars());
    }

    @Test
    void noShamanNoStars() {
        Player p = new Player("p", Color.RED);
        assertEquals(0, p.countShamanStars());
    }
}
