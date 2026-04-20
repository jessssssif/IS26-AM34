package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.buildings.DiscoutSustentance;
import it.polimi.ingsw.game.model.cards.character.Picker;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SustentanceEventTest {
    @Test
    void paysFoodFirstThenLosesPrestigeForUnfedCharacters() {
        Player p = new Player("p", Color.RED);
        p.addFood(1);
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));

        new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 2).activateEffect(List.of(p), null);

        assertEquals(0, p.getFood());
        assertEquals(-2, p.getPrestige());
    }

    @Test
    void appliesPickerAndBuildingTypeDiscounts() {
        Player p = new Player("p", Color.BLUE);
        p.addFood(0);
        p.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        p.addBuildingCard(new DiscoutSustentance(
                Era.I, CardType.BUILDING, BuildingName.DISCOUNT_SUSTENTANCE, 0, CharacterCard::isArtist));

        new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 3).activateEffect(List.of(p), null);

        // food needed: 3 chars - picker(3) - artistBuilding(2) = -2 → 0
        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    private static final class TestCharacter extends CharacterCard {
        private TestCharacter(CharacterType type) { super(Era.I, CardType.CHARACTER, type, 2); }
    }
}
