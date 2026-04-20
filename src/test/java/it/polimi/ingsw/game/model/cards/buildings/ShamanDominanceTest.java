package it.polimi.ingsw.game.model.cards.buildings;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShamanDominanceTest {
    @Test
    void testGetShamanStarBonus() {
        ShamanDominance card = new ShamanDominance(null, null, null, 0);
        assertEquals(3, card.getShamanStarBonus());
    }
}