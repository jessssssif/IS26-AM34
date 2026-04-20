package it.polimi.ingsw.game.model.cards.buildings;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TotemBonusTest {
    @Test
    void TotemBonusTest() {
        TotemBonus card = new TotemBonus(null, null, null, 0);
        assertEquals(1, card.getTotemBonusExtraFood());
    }
}
