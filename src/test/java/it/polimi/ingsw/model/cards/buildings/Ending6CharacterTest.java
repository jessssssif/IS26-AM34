package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class Ending6CharacterTest {

    @Test
    void countsOnlyCharactersPickedAfterBuildingAcquisition() {
        Player player = new Player("alice", Color.RED);

        // Characters picked before acquiring the building must not count.
        addFullCharacterSet(player);

        Ending6Character ending6 = new Ending6Character(
                CardType.BUILDING, Era.I, BuildingName.ENDING6CHARACTER, 0);
        player.addBuildingCard(ending6);

        assertEquals(0, ending6.calculateEndGamePrestige(player));
        assertEquals(0, ending6.getLastComputedSets());

        // First full set after acquisition.
        addFullCharacterSet(player);
        assertEquals(6, ending6.calculateEndGamePrestige(player));
        assertEquals(1, ending6.getLastComputedSets());

        // Second full set after acquisition.
        addFullCharacterSet(player);
        assertEquals(12, ending6.calculateEndGamePrestige(player));
        assertEquals(2, ending6.getLastComputedSets());
    }

    @Test
    void emitsDedicatedEndgameBuildingCallbackDuringScoring() {
        Player player = new Player("bob", Color.BLUE);
        CapturingListener listener = new CapturingListener();
        player.setListener(listener);

        Ending6Character ending6 = new Ending6Character(
                CardType.BUILDING, Era.I, BuildingName.ENDING6CHARACTER, 0);
        player.addBuildingCard(ending6);

        addFullCharacterSet(player);

        int computed = player.calculateEndGamePrestige();

        assertEquals(6, computed);
        assertNotNull(listener.lastBuilding);
        assertEquals(BuildingName.ENDING6CHARACTER, listener.lastBuilding.getName());
        assertEquals(6, listener.lastComputedPrestige);
    }

    private static void addFullCharacterSet(Player player) {
        for (CharacterType type : CharacterType.values()) {
            player.addCharacterCard(new TestCharacter(type));
        }
    }

    private static final class TestCharacter extends CharacterCard {
        private TestCharacter(CharacterType type) {
            super(CardType.CHARACTER, Era.I, type, 2);
        }
    }

    private static final class CapturingListener implements PlayerListener {
        private BuildingCard lastBuilding;
        private int lastComputedPrestige;

        @Override
        public void onCharacterCardAdded(Player player, CharacterCard card) {
            // no-op
        }

        @Override
        public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) {
            // no-op
        }

        @Override
        public void onFoodChanged(Player player, int newFood) {
            // no-op
        }

        @Override
        public void onPrestigeChanged(Player player, int newPrestige) {
            // no-op
        }

        @Override
        public void onEndGameBuildingEffectComputed(Player player, BuildingCard building, int computedPrestige) {
            this.lastBuilding = building;
            this.lastComputedPrestige = computedPrestige;
        }
    }
}
