package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.buildings.RitualBoost;
import it.polimi.ingsw.game.model.cards.buildings.RitualShield;
import it.polimi.ingsw.game.model.cards.buildings.ShamanDominance;
import it.polimi.ingsw.game.model.cards.character.Shaman;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RitualEventTest {
    @Test
    void allPlayersTied_gainThenLoseAppliedToEveryone() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        
        // a has shield, b doesn't
        a.addBuildingCard(new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 0));

        Ritual ritual = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 4, 2);
        ritual.activateEffect(List.of(a, b), null);

        // a: 4 gain, 0 loss (shield) = 4
        // b: 4 gain, 2 loss = 2
        assertEquals(4, a.getPrestige());
        assertEquals(2, b.getPrestige());
    }

    @Test
    void partialTieForWinnerAndLoser() {
        Player w1 = new Player("w1", Color.RED);
        Player w2 = new Player("w2", Color.BLUE);
        Player l1 = new Player("l1", Color.BLACK);
        Player l2 = new Player("l2", Color.YELLOW);
        
        w1.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 4, 3));
        w2.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 4, 3));
        l1.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 4, 1));
        l2.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 4, 1));
        
        Ritual ritual = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 10, 5);
        ritual.activateEffect(List.of(w1, w2, l1, l2), null);
        
        assertEquals(10, w1.getPrestige());
        assertEquals(10, w2.getPrestige());
        assertEquals(-5, l1.getPrestige());
        assertEquals(-5, l2.getPrestige());
    }

    @Test
    void soleWinnerWithBoostGetsDouble_andShieldPreventsLoss() {
        Player winner = new Player("w", Color.RED);
        Player loser  = new Player("l", Color.BLUE);

        winner.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 2));
        winner.addBuildingCard(new RitualBoost(Era.I, CardType.BUILDING, BuildingName.RITUAL_BOOST, 0));

        loser.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));
        loser.addBuildingCard(new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 0));

        Ritual ritual = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 3, 2);
        ritual.activateEffect(List.of(winner, loser), null);

        assertEquals(6, winner.getPrestige());
        assertEquals(0, loser.getPrestige());
    }

    @Test
    void shamanDominanceAddsVirtualStarsToRitualCount() {
        Player boosted = new Player("boosted", Color.YELLOW);
        Player plain   = new Player("plain", Color.BLACK);

        boosted.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));
        boosted.addBuildingCard(new ShamanDominance(Era.I, CardType.BUILDING, BuildingName.SHAMAN_DOMINANCE, 0));
        plain.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3));

        Ritual ritual = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 2, 1);
        ritual.activateEffect(List.of(boosted, plain), null);

        assertEquals(2, boosted.getPrestige());
        assertEquals(-1, plain.getPrestige());
    }
}
