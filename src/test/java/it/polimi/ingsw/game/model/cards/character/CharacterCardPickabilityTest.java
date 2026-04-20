package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CharacterCardPickabilityTest {
    @Test
    void hunterIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        assertTrue(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false).isPickable(p));
    }

    @Test
    void shamanIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        assertTrue(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 2).isPickable(p));
    }

    @Test
    void artistIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        assertTrue(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2).isPickable(p));
    }

    @Test
    void inventorIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        assertTrue(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOAT).isPickable(p));
    }

    @Test
    void pickerIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        assertTrue(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3).isPickable(p));
    }

    @Test
    void constructorIsAlwaysPickable() {
        Player p = new Player("p", Color.RED);
        assertTrue(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 2, 3).isPickable(p));
    }

    @Test
    void characterPickableEvenWithZeroFood() {
        Player p = new Player("p", Color.RED);
        assertTrue(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false).isPickable(p));
    }

    @Test
    void buildingNotPickableWhenPlayerCannotAfford() {
        Player p = new Player("p", Color.RED); // food = 0
        BuildingCard b = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 3);
        assertFalse(b.isPickable(p));
    }

    @Test
    void buildingPickableWhenPlayerCanAfford() {
        Player p = new Player("p", Color.RED);
        p.addFood(3);
        BuildingCard b = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 3);
        assertTrue(b.isPickable(p));
    }

    @Test
    void eventCardIsNeverPickable() {
        Player p = new Player("p", Color.RED);
        assertFalse(new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1).isPickable(p));
    }

    @Test
    void characterIsAvailableForSufficientPlayerCount() {
        Hunter c = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 3, false);
        assertTrue(c.isAvailableFor(3));
        assertTrue(c.isAvailableFor(5));
        assertFalse(c.isAvailableFor(2));
    }

    @Test
    void buildingNotPickableAfterPlayerSpendsFoodOnAnotherBuilding() {
        // Verifies pickability is re-evaluated dynamically after resource changes
        Player p = new Player("p", Color.RED);
        p.addFood(3);

        BuildingCard affordable = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
        BuildingCard expensive  = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.EXTRA_TURN, 2);

        assertTrue(affordable.isPickable(p));
        assertTrue(expensive.isPickable(p));

        p.addBuildingCard(affordable); // costs 3 food → food becomes 0
        assertFalse(expensive.isPickable(p));
    }
}
