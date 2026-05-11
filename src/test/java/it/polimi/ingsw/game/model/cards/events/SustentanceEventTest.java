package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.buildings.DiscountSustentance;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.character.Picker;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import it.polimi.ingsw.game.model.cards.character.Artist;

import static org.junit.jupiter.api.Assertions.*;

class SustentanceEventTest {
    private static final Sustentance SUSTENTANCE = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 2);

    @Test
    void exactFoodPaidNoPrestigeLoss() {
        Player p = new Player("p", Color.RED);
        p.addFood(2);
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void noFoodLosesPrestigeForEachUnfedCharacter() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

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

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

        assertEquals(0, p.getFood());
        assertEquals(-4, p.getPrestige());
    }

    @Test
    void cannotSkipFoodToPreservePP() {
        Player p = new Player("p", Color.RED);
        p.addFood(1);
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

        assertEquals(0, p.getFood());
        assertEquals(-2, p.getPrestige());
    }

    @Test
    void pickerReducesFoodNeeded() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
        p.addCharacterCard(new TestCharacter(CharacterType.HUNTER));
        p.addCharacterCard(new TestCharacter(CharacterType.ARTIST));

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void buildingTypeDiscountReducesFoodNeeded() {
        Player p = new Player("p", Color.RED);
        // Must use real Artist cards — TestCharacter doesn't override isArtist()
        p.addCharacterCard(new Artist(
                Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(
                Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Hunter(
                Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addBuildingCard(new DiscountSustentance(
                Era.I, CardType.BUILDING, BuildingName.DISCOUNT_SUSTENTANCE, 0, CharacterCard::isArtist));

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

        // 3 chars - 2 artist discount = 1 to pay, food=0 → 1 unfed
        assertEquals(0, p.getFood());
        assertEquals(-2, p.getPrestige());
    }

    @Test
    void noCharactersNothingToPay() {
        Player p = new Player("p", Color.RED);
        p.addFood(5);

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

        assertEquals(5, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void pointLostPerCharacterPreserved() {
        Sustentance s = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 3);
        assertEquals(3, s.getPointLostPerCharacter());
    }

    // ── Picker stacking (regolamento pag.5: "ogni Raccoglitore → sconto 3 Cibi") ──

    @Test
    void singlePickerReducesFoodNeededByThree() {
        Player p = new Player("p", Color.RED);
        // 4 chars (3 hunters + 1 picker): needs 4, picker -3 → 1 needed, food=0 → 1 unfed
        for (int i = 0; i < 3; i++)
            p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

        assertEquals(-2, p.getPrestige(), "1 unfed × 2 PP = -2");
    }

    @Test
    void twoPickersStackDiscount() {
        Player p = new Player("p", Color.RED);
        // 8 chars (6 hunters + 2 pickers): needs 8, 2 pickers -6 → 2 needed, food=2 → all fed
        for (int i = 0; i < 6; i++)
            p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
        p.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
        p.addFood(2);

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

        assertEquals(0, p.getFood(),    "All 2 food paid");
        assertEquals(0, p.getPrestige(),"All fed → no PP loss");
    }

    @Test
    void pickerDiscountCannotReduceFoodNeededBelowZero() {
        Player p = new Player("p", Color.RED);
        // 1 char + 2 pickers: max(0, 1 - 6) = 0 food needed
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
        p.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
        p.addFood(5);

        SUSTENTANCE.activateEffect(List.of(p), java.util.List.of());

        assertEquals(5, p.getFood(),    "No food paid when discount covers all characters");
        assertEquals(0, p.getPrestige(),"No unfed characters");
    }

    private static final class TestCharacter extends CharacterCard {
        TestCharacter(CharacterType type) { super(Era.I, CardType.CHARACTER, type, 2); }
    }
}