package it.polimi.ingsw.game.model;

import it.polimi.ingsw.game.controller.listener.PlayerListener;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.buildings.SetEndingPoints;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerCoreRulesTest {
    @Test
    void constructorDiscountFloorsCostAtZero() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 2, 1));
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 3, 1));

        BuildingCard expensive = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.EXTRA_TURN, 4);
        BuildingCard cheap     = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.EXTRA_TURN, 2);

        assertEquals(5, p.getTotalConstructorDiscount());
        assertEquals(0, p.getEffectiveCost(expensive));
        assertEquals(0, p.getEffectiveCost(cheap));
    }

    @Test
    void affordabilityUsesEffectiveBuildingCost() {
        Player p = new Player("p", Color.BLUE);
        p.addFood(1);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 1, 0));

        BuildingCard b = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 2);
        assertTrue(p.canAfford(b));  // effective cost = 2 - 1 = 1

        Player q = new Player("q", Color.BLACK);
        q.addFood(1);
        assertFalse(q.canAfford(b)); // no discount, costs 2 but only has 1
    }

    @Test
    void addBuildingCardDeductsFoodAndBecomesUnaffordable() {
        Player p = new Player("p", Color.RED);
        p.addFood(4);

        BuildingCard first  = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
        BuildingCard second = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 2);

        assertTrue(p.canAfford(first));
        assertTrue(p.canAfford(second));

        p.addBuildingCard(first); // spends 3 food → food = 1

        assertFalse(p.canAfford(second)); // 2 > 1
        assertEquals(1, p.getFood());
    }

    @Test
    void listenerReceivesCardResourceAndEndgameCallbacks() {
        Player p = new Player("p", Color.RED);
        CountingListener listener = new CountingListener();
        p.setListener(listener);

        p.addFood(5);
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addBuildingCard(new SetEndingPoints(Era.I, CardType.BUILDING, BuildingName.SET_ENDING_POINTS, 2));
        p.removeFood(1);
        p.addPrestige(2);
        p.removePrestige(1);
        p.calculateEndGamePrestige();

        assertEquals(1, listener.characterAdded);
        assertEquals(1, listener.buildingAdded);
        assertEquals(3, listener.foodChanged); // addFood + addBuilding(removeFood) + removeFood
        assertEquals(2, listener.prestigeChanged);
        assertEquals(1, listener.endgameComputed);
    }

    private static final class CountingListener implements PlayerListener {
        int characterAdded, buildingAdded, foodChanged, prestigeChanged, endgameComputed;

        @Override public void onCharacterCardAdded(Player player, CharacterCard card) { characterAdded++; }
        @Override public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) { buildingAdded++; }
        @Override public void onFoodChanged(Player player, int newFood) { foodChanged++; }
        @Override public void onPrestigeChanged(Player player, int newPrestige) { prestigeChanged++; }
        @Override public void onEndGameBuildingEffectComputed(Player player, BuildingCard building, int computedPrestige) { endgameComputed++; }
    }
}
