package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.controller.listener.PlayerListener;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EndgameBuildingsFlowTest {

    /**
     * Full end-game scoring flow:
     * - 2 Constructors (presige=3, prestige=4) → 7 Prestige from characters
     * - 2 Artists                   → 10 Prestige (1 pair × 10)
     * - 2 Hunters                   → 0 end-game Prestige
     * - EndingBoost                 → +7 Prestige (mirrors constructor total)
     * - EndingCharacters (HUNTER×2) → +4 Prestige (2 × 2 Prestige per hunter)
     * - SetEndingPoints             → +25 Prestige
     * Total: 17 + 7 + 4 + 25 = 53
     */
    @Test
    void computesAllEndgameBuildingsAndEmitsListenerEvents() {
        Player player = new Player("eve", Color.YELLOW);
        CapturingListener listener = new CapturingListener();
        player.addListener(listener);

        player.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 3));
        player.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 4));
        // Must use real Artist/Hunter — TestCharacter doesn't override isArtist()/isHunter()
        player.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));

        player.addBuildingCard(new EndingBoost(Era.I, CardType.BUILDING, BuildingName.ENDING_BOOST, 0));
        player.addBuildingCard(new EndingCharacters(Era.I, CardType.BUILDING, BuildingName.ENDING_CHARACTERS, 0,
                2, CharacterCard::isHunter, "HUNTER"));
        player.addBuildingCard(new SetEndingPoints(Era.I, CardType.BUILDING, BuildingName.SET_ENDING_POINTS, 0));

        int total = player.calculateEndGamePrestige();

        assertEquals(53, total);
        assertEquals(3, listener.endgameBuildingEvents);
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