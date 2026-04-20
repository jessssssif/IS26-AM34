package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.cards.buildings.PaintingBoost;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class PaintingsAdvancedTest {
    @Test
    public void testPaintingsWithBoost() {
        // maxArtists = 1
        Paintings paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        Player p1 = new Player("P1", null);
        
        // P1 has 2 artists (more than maxArtists)
        p1.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 0));
        p1.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 0));
        
        // Add PaintingBoost
        p1.addBuildingCard(new PaintingBoost(Era.II, CardType.BUILDING, BuildingName.PAINTING_BOOST, 3));
        
        List<Player> players = Arrays.asList(p1);
        paintings.activateEffect(players, null);
        
        // Prestige gained: 2 artists * 2 gain = 4
        assertEquals(4, p1.getPrestige());
        // Food gained: 2 artists * 1 bonus = 2
        assertEquals(2, p1.getFood());
    }
}
