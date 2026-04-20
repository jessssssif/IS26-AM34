package it.polimi.ingsw.game.model;

import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Inventor;
import it.polimi.ingsw.game.model.cards.buildings.SetEndingPoints;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.InventorIcon;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class PlayerScoringTest {
    @Test
    public void testFullScoring() {
        Player p = new Player("Scorer", null);
        
        // 1. Artists: 10 per couple
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 0));
        assertEquals(0, p.calculateEndGamePrestige());
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 0));
        assertEquals(10, p.calculateEndGamePrestige());
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 0));
        assertEquals(10, p.calculateEndGamePrestige()); // 3 artists = 1 couple
        
        // 2. Constructors: prestige on card
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 0, 0, 5));
        assertEquals(15, p.calculateEndGamePrestige());
        
        // 3. Inventors: count * distinct icons
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 0, InventorIcon.BREAD));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 0, InventorIcon.BOAT));
        // 2 inventors * 2 icons = 4 PP
        assertEquals(19, p.calculateEndGamePrestige());
        
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 0, InventorIcon.BREAD));
        // 3 inventors * 2 icons = 6 PP
        assertEquals(21, p.calculateEndGamePrestige());
        
        // 4. Buildings
        p.addFood(10); // allow adding building
        p.addBuildingCard(new SetEndingPoints(Era.III, CardType.BUILDING, BuildingName.SET_ENDING_POINTS, 6));
        // 21 + 25 = 46
        assertEquals(46, p.calculateEndGamePrestige());
    }
}
