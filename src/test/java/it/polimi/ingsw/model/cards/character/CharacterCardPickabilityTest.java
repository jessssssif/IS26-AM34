package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.events.Hunt;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CharacterCardPickabilityTest {

    @Test
    void hunterIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        Hunter c = new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false);
        assertTrue(c.isPickable(p));
    }

    @Test
    void shamanIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        Shaman c = new Shaman(CardType.CHARACTER, Era.I, CharacterType.SHAMAN, 2, 2);
        assertTrue(c.isPickable(p));
    }

    @Test
    void artistIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        Artist c = new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2);
        assertTrue(c.isPickable(p));
    }

    @Test
    void inventorIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        Inventor c = new Inventor(CardType.CHARACTER, Era.I, CharacterType.INVENTOR, 2, InventorIcon.BOAT);
        assertTrue(c.isPickable(p));
    }

    @Test
    void pickerIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        Picker c = new Picker(CardType.CHARACTER, Era.I, CharacterType.PICKER, 2, 3);
        assertTrue(c.isPickable(p));
    }

    @Test
    void constructorIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        Constructor c = new Constructor(CardType.CHARACTER, Era.I, CharacterType.CONSTRUCTOR, 2, 2, 3);
        assertTrue(c.isPickable(p));
    }

    @Test
    void characterPickableEvenWithZeroFood() {
        Player p = new Player("p", Color.RED); // food = 0
        Hunter c = new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false);
        assertTrue(c.isPickable(p));
    }

    @Test
    void buildingNotPickableWhenPlayerCannotAfford() {
        Player p = new Player("p", Color.RED); // food = 0
        BuildingCard b = new BuildingCard(CardType.BUILDING, Era.I, BuildingName.HUNT_BOOST, 3);
        assertFalse(b.isPickable(p));
    }

    @Test
    void buildingPickableWhenPlayerCanAfford() {
        Player p = new Player("p", Color.RED);
        p.addFood(3);
        BuildingCard b = new BuildingCard(CardType.BUILDING, Era.I, BuildingName.HUNT_BOOST, 3);
        assertTrue(b.isPickable(p));
    }

    @Test
    void eventCardIsNeverPickable() {
        Player p = new Player("p", Color.RED);
        Hunt h = new Hunt(CardType.EVENT, Era.I, EventCardType.HUNT, 1);
        assertFalse(h.isPickable(p));
    }

    @Test
    void characterIsAvailableForSufficientPlayerCount() {
        Hunter c = new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 3, false);
        assertTrue(c.isAvailableFor(3));
        assertTrue(c.isAvailableFor(5));
        assertFalse(c.isAvailableFor(2));
    }
}
