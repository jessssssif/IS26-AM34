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

    private static final Sustentance SUSTENTANCE = new Sustentance(CardType.EVENT, Era.I, EventCardType.SUSTENANCE, 2);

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
        assertEquals(-6, p.getPrestige()); // 3 unfed × 2 PP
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
        assertEquals(-4, p.getPrestige()); // 1 paid, 2 unfed × 2 PP
    }

    @Test
    void cannotSkipFoodToPreservePP() {
        // Per rulebook: you MUST pay food first, then lose PP for remainder
        Player p = new Player("p", Color.RED);
        p.addFood(1);
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));

        SUSTENTANCE.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood()); // food paid first
        assertEquals(-2, p.getPrestige()); // only 1 unfed
    }

    @Test
    void pickerReducesFoodNeeded() {
        Player p = new Player("p", Color.RED);
        p.addFood(0);
        // 1 Picker = 3 food discount; 3 characters - 3 discount = 0 to pay
        p.addCharacterCard(new Picker(CardType.CHARACTER, Era.I, CharacterType.PICKER, 2, 3));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));

        SUSTENTANCE.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige()); // no unfed
    }

    @Test
    void buildingTypeDiscountReducesFoodNeeded() {
        Player p = new Player("p", Color.RED);
        p.addFood(0);
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        // building discounts 1 food per Artist → 2 food discount
        p.addBuildingCard(new DiscoutSustentance(
                CardType.BUILDING, Era.I, BuildingName.DISCOUNT_SUSTENTANCE, 0, CharacterType.ARTIST));

        SUSTENTANCE.activateEffect(List.of(p), null);

        // 3 characters - 2 artist discount = 1 to pay, but food is 0 → 1 unfed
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
        Sustentance s = new Sustentance(CardType.EVENT, Era.I, EventCardType.SUSTENANCE, 3);
        assertEquals(3, s.getPointLostPerCharacter());
    }

    private static final class TestCharacter extends CharacterCard {
        TestCharacter(CharacterType type) {
            super(CardType.CHARACTER, Era.I, type, 2);
        }
    }
}
