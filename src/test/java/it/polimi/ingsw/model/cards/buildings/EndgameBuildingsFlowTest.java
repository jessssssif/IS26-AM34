package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.Constructor;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EndgameBuildingsFlowTest {

    @Test
    void computesAllEndgameBuildingsAndEmitsListenerEvents() {
        Player player = new Player("eve", Color.YELLOW);
        CapturingListener listener = new CapturingListener();
        player.setListener(listener);

        // Base character scoring contributors.
        player.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 0, 3));
        player.addCharacterCard(new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 0, 4));
        player.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        player.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        player.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        player.addCharacterCard(new TestCharacter(CharacterType.HUNTER));

        // Buildings with end-game effects.
        player.addBuildingCard(new EndingBoost(CardType.BUILDING, Era.I, BuildingName.ENDING_BOOST, 0));
        player.addBuildingCard(new EndingCharacters(
                CardType.BUILDING, Era.I, BuildingName.ENDING_CHARACTERS, 0, CharacterType.HUNTER, 2));
        player.addBuildingCard(new SetEndingPoints(CardType.BUILDING, Era.I, BuildingName.SET_ENDING_POINTS, 0));

        int total = player.calculateEndGamePrestige();

        // Character totals: Constructors 7 + Artists 10 = 17.
        // Building totals: EndingBoost 7 + EndingCharacters(HUNTER x2)*2 = 4 + Flat 25 = 36.
        // Total = 53.
        assertEquals(53, total);
        assertEquals(3, listener.endgameBuildingEvents);
    }

    private static final class TestCharacter extends CharacterCard {
        private TestCharacter(CharacterType type) {
            super(CardType.CHARACTER, Era.I, type, 2);
        }
    }

    private static final class CapturingListener implements PlayerListener {
        private int endgameBuildingEvents = 0;

        @Override
        public void onCharacterCardAdded(Player player, CharacterCard card) { }

        @Override
        public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) { }

        @Override
        public void onFoodChanged(Player player, int newFood) { }

        @Override
        public void onPrestigeChanged(Player player, int newPrestige) { }

        @Override
        public void onEndGameBuildingEffectComputed(Player player, BuildingCard building, int computedPrestige) {
            endgameBuildingEvents++;
        }
    }
}
