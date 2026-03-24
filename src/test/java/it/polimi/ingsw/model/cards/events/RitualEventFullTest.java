package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.buildings.RitualBoost;
import it.polimi.ingsw.model.cards.buildings.RitualShield;
import it.polimi.ingsw.model.cards.buildings.ShamanDominance;
import it.polimi.ingsw.model.cards.character.Shaman;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RitualEventFullTest {

    @Test
    void clearWinnerGainsAndClearLoserLoses() {
        Player winner = new Player("w", Color.RED);
        Player loser  = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 3));
        loser.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 1));

        Ritual ritual = new Ritual(CardType.EVENT, Era.I, EventCardType.RITUAL, 5, 3);
        ritual.activateEffect(List.of(winner, loser), null);

        assertEquals(5, winner.getPrestige());
        assertEquals(-3, loser.getPrestige());
    }

    @Test
    void tiedWinnersEachGain() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        Player c = new Player("c", Color.YELLOW);
        a.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 2));
        b.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 2));
        // c has 0 stars — loser

        Ritual ritual = new Ritual(CardType.EVENT, Era.I, EventCardType.RITUAL, 4, 2);
        ritual.activateEffect(List.of(a, b, c), null);

        assertEquals(4, a.getPrestige());
        assertEquals(4, b.getPrestige());
        assertEquals(-2, c.getPrestige());
    }

    @Test
    void fullTieAllGainThenAllLose() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        // No shamans → all tied at 0 stars

        Ritual ritual = new Ritual(CardType.EVENT, Era.I, EventCardType.RITUAL, 4, 2);
        ritual.activateEffect(List.of(a, b), null);

        // gain 4 then lose 2 → net +2
        assertEquals(2, a.getPrestige());
        assertEquals(2, b.getPrestige());
    }

    @Test
    void ritualShieldPreventsPrestigeLoss() {
        Player winner = new Player("w", Color.RED);
        Player loser  = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 2));
        loser.addBuildingCard(new RitualShield(CardType.BUILDING, Era.I, BuildingName.RITUAL_SHIELD, 0));

        Ritual ritual = new Ritual(CardType.EVENT, Era.I, EventCardType.RITUAL, 3, 5);
        ritual.activateEffect(List.of(winner, loser), null);

        assertEquals(3, winner.getPrestige());
        assertEquals(0, loser.getPrestige()); // shielded — no loss
    }

    @Test
    void ritualBoostDoublesPrestigeForSoleWinnerOnly() {
        Player winner = new Player("w", Color.RED);
        Player loser  = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 3));
        winner.addBuildingCard(new RitualBoost(CardType.BUILDING, Era.I, BuildingName.RITUAL_BOOST, 0));
        loser.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 1));

        Ritual ritual = new Ritual(CardType.EVENT, Era.I, EventCardType.RITUAL, 3, 1);
        ritual.activateEffect(List.of(winner, loser), null);

        assertEquals(6, winner.getPrestige()); // doubled because sole winner
        assertEquals(-1, loser.getPrestige());
    }

    @Test
    void ritualBoostDoesNotDoubleWhenWinnersTied() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 2));
        b.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 2));
        a.addBuildingCard(new RitualBoost(CardType.BUILDING, Era.I, BuildingName.RITUAL_BOOST, 0));

        Ritual ritual = new Ritual(CardType.EVENT, Era.I, EventCardType.RITUAL, 3, 1);
        ritual.activateEffect(List.of(a, b), null);

        // a and b are tied — boost does NOT apply
        assertEquals(3, a.getPrestige());
        assertEquals(3, b.getPrestige());
    }

    @Test
    void shamanDominanceAddsVirtualStars() {
        Player boosted = new Player("b", Color.RED);
        Player plain   = new Player("p", Color.BLUE);
        boosted.addCharacterCard(new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 1));
        boosted.addBuildingCard(new ShamanDominance(CardType.BUILDING, Era.I, BuildingName.SHAMAN_DOMINANCE, 0));
        // boosted has 1+3=4 stars; plain has 0 stars

        Ritual ritual = new Ritual(CardType.EVENT, Era.I, EventCardType.RITUAL, 2, 1);
        ritual.activateEffect(List.of(boosted, plain), null);

        assertEquals(2, boosted.getPrestige());
        assertEquals(-1, plain.getPrestige());
    }

    @Test
    void gainAndLosePrestigeValuesPreserved() {
        Ritual r = new Ritual(CardType.EVENT, Era.I, EventCardType.RITUAL, 7, 4);
        assertEquals(7, r.getGainPrestige());
        assertEquals(4, r.getLosePrestige());
    }
}
