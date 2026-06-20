package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.buildings.HuntBoost;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HuntEventTest {
    @Test
    void noHuntersGivesNothingToAnyPlayer() {
        Player p = new Player("p", Color.RED);
        Hunt hunt = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 2);
        hunt.activateEffect(List.of(p), java.util.List.of());
        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void twoHuntersOnePrestigePerHunter() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));

        Hunt hunt = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);
        hunt.activateEffect(List.of(p), java.util.List.of());

        assertEquals(2, p.getFood());
        assertEquals(2, p.getPrestige());
    }

    @Test
    void huntBoostAddsExtraFoodAndPrestigePerHunter() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addBuildingCard(new HuntBoost(Era.I, CardType.BUILDING, BuildingCardType.HUNT_BOOST, 0));

        Hunt hunt = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 2);
        hunt.activateEffect(List.of(p), java.util.List.of());

        assertEquals(4, p.getFood());
        assertEquals(6, p.getPrestige());
    }

    @Test
    void huntResolvedForMultiplePlayers() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));

        Hunt hunt = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);
        hunt.activateEffect(List.of(a, b), java.util.List.of());

        assertEquals(1, a.getFood());
        assertEquals(0, b.getFood());
    }

    @Test
    void huntPrestigeValueOnCardIsPreserved() {
        Hunt hunt = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 3);
        assertEquals(3, hunt.getPrestige());
    }
}
