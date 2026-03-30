package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.Artist;
import it.polimi.ingsw.model.cards.character.Constructor;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EndgameBuildingsFlowTest {

    /**
     * Full end-game scoring flow:
     * - 2 Constructors (pp=3, pp=4) → 7 PP from characters
     * - 2 Artists                   → 10 PP (1 pair × 10)
     * - 2 Hunters                   → 0 end-game PP
     * - EndingBoost                 → +7 PP  (mirrors constructor total)
     * - EndingCharacters (HUNTER×2) → +4 PP  (2 × 2 PP per hunter)
     * - SetEndingPoints             → +25 PP
     * Total: 17 + 7 + 4 + 25 = 53
     */
    @Test
    void computesAllEndgameBuildingsAndEmitsListenerEvents() {
        Player player = new Player("eve", Color.YELLOW);
        CapturingListener listener = new CapturingListener();
        player.setListener(listener);

        player.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 3));
        player.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 4));
        // Must use real Artist/Hunter — TestCharacter doesn't override isArtist()/isHunter()
        player.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));

        player.addBuildingCard(new EndingBoost(Era.I, CardType.BUILDING, BuildingName.ENDING_BOOST, 0));
        player.addBuildingCard(new EndingCharacters(Era.I, CardType.BUILDING, BuildingName.ENDING_CHARACTERS, 0,
                2, CharacterCard::isHunter));
        player.addBuildingCard(new SetEndingPoints(Era.I, CardType.BUILDING, BuildingName.SET_ENDING_POINTS, 0));

        int total = player.calculateEndGamePrestige();

        assertEquals(53, total);
        assertEquals(3, listener.endgameBuildingEvents);
    }

    private static final class TestCharacter extends CharacterCard {
        private TestCharacter(CharacterType type) {
            super(Era.I, CardType.CHARACTER, type, 2);
        }
    }

    private static final class CapturingListener implements PlayerListener {
        private int endgameBuildingEvents = 0;

        @Override public void onCharacterCardAdded(Player player, CharacterCard card) { }
        @Override public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) { }
        @Override public void onFoodChanged(Player player, int newFood) { }
        @Override public void onPrestigeChanged(Player player, int newPrestige) { }

        @Override
        public void onEndGameBuildingEffectComputed(Player player, BuildingCard building, int computedPrestige) {
            endgameBuildingEvents++;
        }
    }
}