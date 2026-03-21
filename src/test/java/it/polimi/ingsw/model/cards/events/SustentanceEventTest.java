package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.buildings.DiscoutSustentance;
import it.polimi.ingsw.model.cards.character.Picker;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;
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

        Sustentance s = new Sustentance(CardType.EVENT, Era.I, EventCardType.SUSTENANCE, 2);
        s.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood());     // must pay the available food
        assertEquals(-2, p.getPrestige()); // 1 unfed * 2 PP loss
    }

    @Test
    void appliesPickerAndBuildingTypeDiscounts() {
        Player p = new Player("p", Color.BLUE);
        p.addFood(0);
        p.addCharacterCard(new Picker(CardType.CHARACTER, Era.I, CharacterType.PICKER, 2, 3));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        p.addBuildingCard(new DiscoutSustentance(
                CardType.BUILDING, Era.I, BuildingName.DISCOUNT_SUSTENTANCE, 0, CharacterType.ARTIST));

        Sustentance s = new Sustentance(CardType.EVENT, Era.I, EventCardType.SUSTENANCE, 3);
        s.activateEffect(List.of(p), null);

        // food needed: characters(3) - picker(3) - artistBuilding(2) => 0
        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    private static final class TestCharacter extends CharacterCard {
        private TestCharacter(CharacterType type) {
            super(CardType.CHARACTER, Era.I, type, 2);
        }
    }
}
