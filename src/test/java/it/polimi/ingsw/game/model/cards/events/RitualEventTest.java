package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.buildings.RitualBoost;
import it.polimi.ingsw.game.model.cards.buildings.RitualShield;
import it.polimi.ingsw.game.model.cards.buildings.ShamanDominance;
import it.polimi.ingsw.game.model.cards.character.Shaman;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RitualEventTest {
    @Test
    void clearWinnerGainsAndClearLoserLoses() {
        Player winner = new Player("w", Color.RED);
        Player loser = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3));
        loser.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 5, 3).activateEffect(List.of(winner, loser), java.util.List.of());

        assertEquals(5, winner.getPrestige());
        assertEquals(-3, loser.getPrestige());
    }

    @Test
    void tiedWinnersEachGain() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        Player c = new Player("c", Color.YELLOW);
        a.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 2));
        b.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 2));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 4, 2).activateEffect(List.of(a, b, c), java.util.List.of());

        assertEquals(4, a.getPrestige());
        assertEquals(4, b.getPrestige());
        assertEquals(-2, c.getPrestige());
    }

    @Test
    void fullTieAllGainThenAllLose() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 4, 2).activateEffect(List.of(a, b), java.util.List.of());

        assertEquals(2, a.getPrestige());
        assertEquals(2, b.getPrestige());
    }

    @Test
    void ritualShieldPreventsPrestigeLoss() {
        Player winner = new Player("w", Color.RED);
        Player loser = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 2));
        loser.addBuildingCard(new RitualShield(Era.I, CardType.BUILDING, BuildingCardType.RITUAL_SHIELD, 0));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 3, 5).activateEffect(List.of(winner, loser), java.util.List.of());

        assertEquals(3, winner.getPrestige());
        assertEquals(0, loser.getPrestige());
    }

    @Test
    void ritualBoostDoublesForSoleWinnerOnly() {
        Player winner = new Player("w", Color.RED);
        Player loser = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3));
        winner.addBuildingCard(new RitualBoost(Era.I, CardType.BUILDING, BuildingCardType.RITUAL_BOOST, 0));
        loser.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 3, 1).activateEffect(List.of(winner, loser), java.util.List.of());

        assertEquals(6, winner.getPrestige());
        assertEquals(-1, loser.getPrestige());
    }

    @Test
    void ritualBoostDoesNotDoubleWhenWinnersTied() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 2));
        b.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 2));
        a.addBuildingCard(new RitualBoost(Era.I, CardType.BUILDING, BuildingCardType.RITUAL_BOOST, 0));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 3, 1).activateEffect(List.of(a, b), java.util.List.of());

        assertEquals(2, a.getPrestige());
        assertEquals(2, b.getPrestige());
    }

    @Test
    void shamanDominanceAddsVirtualStars() {
        Player boosted = new Player("b", Color.RED);
        Player plain = new Player("p", Color.BLUE);
        boosted.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));
        boosted.addBuildingCard(new ShamanDominance(Era.I, CardType.BUILDING, BuildingCardType.SHAMAN_DOMINANCE, 0));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 2, 1).activateEffect(List.of(boosted, plain), java.util.List.of());

        assertEquals(2, boosted.getPrestige());
        assertEquals(-1, plain.getPrestige());
    }

    @Test
    void gainAndLosePrestigeValuesPreserved() {
        Ritual r = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 7, 4);
        assertEquals(7, r.getGainPrestige());
        assertEquals(4, r.getLosePrestige());
    }
}