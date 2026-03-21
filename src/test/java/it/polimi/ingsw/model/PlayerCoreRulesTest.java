package it.polimi.ingsw.model;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.character.Constructor;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerCoreRulesTest {

    @Test
    void constructorDiscountComesFromConstructorsAndCostFloorsAtZero() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 2, 1));
        p.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 3, 1));

        BuildingCard expensive = new BuildingCard(CardType.BUILDING, Era.I, BuildingName.EXTRA_TURN, 4);
        BuildingCard cheap = new BuildingCard(CardType.BUILDING, Era.I, BuildingName.EXTRA_TURN, 2);

        assertEquals(5, p.getTotalConstructorDiscount());
        assertEquals(0, p.getEffectiveCost(expensive));
        assertEquals(0, p.getEffectiveCost(cheap));
    }

    @Test
    void affordabilityUsesEffectiveBuildingCost() {
        Player p = new Player("p", Color.BLUE);
        p.addFood(1);
        p.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 1, 0));

        BuildingCard b = new BuildingCard(CardType.BUILDING, Era.I, BuildingName.HUNT_BOOST, 2);
        assertTrue(p.canAfford(b));

        Player q = new Player("q", Color.BLACK);
        q.addFood(1);
        assertFalse(q.canAfford(b));
    }
}
