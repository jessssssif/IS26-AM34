package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.buildings.DiscoutSustentance;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.cards.character.Picker;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SustentanceEventFullTest {

    private static final Sustentance SUSTENTANCE = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 2);

    @Test
    void exactFoodPaidNoPrestigeLoss() {
        Player p = new Player("p", Color.RED);
        p.addFood(2);
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));

        SUSTENTANCE.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void noFoodLosesPrestigeForEachUnfedCharacter() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));

        SUSTENTANCE.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood());
        assertEquals(-6, p.getPrestige());
    }

    @Test
    void partialFoodPaidThenPrestigeForRemainder() {
        Player p = new Player("p", Color.RED);
        p.addFood(1);
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));

        SUSTENTANCE.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood());
        assertEquals(-4, p.getPrestige());
    }

    @Test
    void cannotSkipFoodToPreservePP() {
        Player p = new Player("p", Color.RED);
        p.addFood(1);
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));

        SUSTENTANCE.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood());
        assertEquals(-2, p.getPrestige());
    }

    @Test
    void pickerReducesFoodNeeded() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));

        SUSTENTANCE.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void buildingTypeDiscountReducesFoodNeeded() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addBuildingCard(new DiscoutSustentance(
                Era.I, CardType.BUILDING, BuildingName.DISCOUNT_SUSTENTANCE, 0, CharacterCard::isArtist));

        SUSTENTANCE.activateEffect(List.of(p), null);

        // 3 chars - 2 artist discount = 1 to pay, food=0 → 1 unfed
        assertEquals(0, p.getFood());
        assertEquals(-2, p.getPrestige());
    }

    @Test
    void noCharactersNothingToPay() {
        Player p = new Player("p", Color.RED);
        p.addFood(5);

        SUSTENTANCE.activateEffect(List.of(p), null);

        assertEquals(5, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void pointLostPerCharacterPreserved() {
        Sustentance s = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 3);
        assertEquals(3, s.getPointLostPerCharacter());
    }

    private static final class TestCharacter extends CharacterCard {
        TestCharacter(CharacterType type) { super(Era.I, CardType.CHARACTER, type, 2); }
    }
}
