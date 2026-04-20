package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Ending6Character grants 6 Prestige per complete set of all 6 character types at end game.
 * Unlike Set6Characters (which only counts post-acquisition for food),
 * Ending6Character counts ALL characters in the tribe at the time of calculateEndGamePrestige().
 */
class Ending6CharacterTest {

    @Test
    void countsAllCharactersInTribeIncludingPreAcquisition() {
        Player player = new Player("alice", Color.RED);
        addFullCharacterSet(player); // 6 chars: 1 of each type

        Ending6Character ending6 = new Ending6Character(Era.I, CardType.BUILDING, BuildingName.ENDING6CHARACTER, 0);
        player.addBuildingCard(ending6);

        // 1 set already present → 6 PP
        assertEquals(6, ending6.calculateEndGamePrestige(player));
        assertEquals(1, ending6.getLastComputedSets());

        addFullCharacterSet(player); // now 2 complete sets
        assertEquals(12, ending6.calculateEndGamePrestige(player));
        assertEquals(2, ending6.getLastComputedSets());

        addFullCharacterSet(player); // now 3 complete sets
        assertEquals(18, ending6.calculateEndGamePrestige(player));
        assertEquals(3, ending6.getLastComputedSets());
    }

    @Test
    void noSetGivesZeroPoints() {
        Player player = new Player("bob", Color.BLUE);
        // Only 5 types - no complete set
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Hunter(
                Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Shaman(
                Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Artist(
                Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Constructor(
                Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 1, 2));
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Inventor(
                Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2,
                it.polimi.ingsw.game.model.enums.InventorIcon.BREAD));
        // No Picker → no complete set

        Ending6Character ending6 = new Ending6Character(Era.I, CardType.BUILDING, BuildingName.ENDING6CHARACTER, 0);
        player.addBuildingCard(ending6);

        assertEquals(0, ending6.calculateEndGamePrestige(player));
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private void addFullCharacterSet(Player player) {
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Hunter(
                Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Shaman(
                Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Artist(
                Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Constructor(
                Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 1, 2));
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Inventor(
                Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2,
                it.polimi.ingsw.game.model.enums.InventorIcon.BREAD));
        player.addCharacterCard(new it.polimi.ingsw.game.model.cards.character.Picker(
                Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
    }
}