package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.character.Shaman;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class RitualAdvancedTest {
    @Test
    public void testRitualWithDifferentStars() {
        Ritual ritual = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 10, 5);
        Player p1 = new Player("P1", null);
        Player p2 = new Player("P2", null);
        
        // P1 has 1 star
        p1.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 0, 1));
        // P2 has 0 stars
        
        List<Player> players = Arrays.asList(p1, p2);
        ritual.activateEffect(players, null);
        
        assertEquals(10, p1.getPrestige());
        assertEquals(-5, p2.getPrestige());
    }

    @Test
    public void testRitualWithTie() {
        Ritual ritual = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 10, 5);
        Player p1 = new Player("P1", null);
        Player p2 = new Player("P2", null);
        Player p3 = new Player("P3", null);
        
        // P1 and P2 have 1 star
        p1.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 0, 1));
        p2.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 0, 1));
        // P3 has 0 stars
        
        List<Player> players = Arrays.asList(p1, p2, p3);
        ritual.activateEffect(players, null);
        
        assertEquals(10, p1.getPrestige());
        assertEquals(10, p2.getPrestige());
        assertEquals(-5, p3.getPrestige());
    }

    @Test
    public void testRitualWithBoost() {
        Ritual ritual = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 10, 5);
        Player p1 = new Player("P1", null);
        Player p2 = new Player("P2", null);
        
        p1.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 0, 1));
        p1.addBuildingCard(new it.polimi.ingsw.game.model.cards.buildings.RitualBoost(Era.II, CardType.BUILDING, it.polimi.ingsw.game.model.enums.BuildingName.RITUAL_BOOST, 3));
        
        List<Player> players = Arrays.asList(p1, p2);
        ritual.activateEffect(players, null);
        
        assertEquals(20, p1.getPrestige());
    }

    @Test
    public void testRitualWithShield() {
        Ritual ritual = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 10, 5);
        Player p1 = new Player("P1", null);
        Player p2 = new Player("P2", null);
        
        p1.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 0, 1));
        p2.addBuildingCard(new it.polimi.ingsw.game.model.cards.buildings.RitualShield(Era.I, CardType.BUILDING, it.polimi.ingsw.game.model.enums.BuildingName.RITUAL_SHIELD, 3));
        
        List<Player> players = Arrays.asList(p1, p2);
        ritual.activateEffect(players, null);
        
        assertEquals(10, p1.getPrestige());
        assertEquals(0, p2.getPrestige());
    }
}
