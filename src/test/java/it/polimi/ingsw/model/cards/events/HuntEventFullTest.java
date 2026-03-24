package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.buildings.HuntBoost;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HuntEventFullTest {

    @Test
    void noHuntersGivesNothingToAnyPlayer() {
        Player p = new Player("p", Color.RED);
        Hunt hunt = new Hunt(CardType.EVENT, Era.I, EventCardType.HUNT, 2);
        hunt.activateEffect(List.of(p), null);
        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void twoHuntersOnePrestigePerHunter() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));

        Hunt hunt = new Hunt(CardType.EVENT, Era.I, EventCardType.HUNT, 1);
        hunt.activateEffect(List.of(p), null);

        assertEquals(2, p.getFood());     // 2 hunters × 1 base food
        assertEquals(2, p.getPrestige()); // 2 hunters × 1 base prestige
    }

    @Test
    void huntBoostAddsExtraFoodAndPrestigePerHunter() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        p.addBuildingCard(new HuntBoost(CardType.BUILDING, Era.I, BuildingName.HUNT_BOOST, 0));

        Hunt hunt = new Hunt(CardType.EVENT, Era.I, EventCardType.HUNT, 2);
        hunt.activateEffect(List.of(p), null);

        assertEquals(4, p.getFood());     // 2 × (1 base + 1 boost)
        assertEquals(6, p.getPrestige()); // 2 × (2 base + 1 boost)
    }

    @Test
    void huntResolvedForMultiplePlayers() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        // b has no hunters

        Hunt hunt = new Hunt(CardType.EVENT, Era.I, EventCardType.HUNT, 1);
        hunt.activateEffect(List.of(a, b), null);

        assertEquals(1, a.getFood());
        assertEquals(0, b.getFood());
    }

    @Test
    void huntPrestigeValueOnCardIsPreserved() {
        Hunt hunt = new Hunt(CardType.EVENT, Era.I, EventCardType.HUNT, 3);
        assertEquals(3, hunt.getPrestige());
    }
}
