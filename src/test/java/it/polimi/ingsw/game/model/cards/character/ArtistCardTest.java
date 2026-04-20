package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArtistCardTest {
    @Test
    void oneArtistScoresZero() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        // 1 artist → 0 complete pairs → 0 PP
        assertEquals(0, p.calculateEndGamePrestige());
    }

    @Test
    void twoArtistsScoresTen() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        assertEquals(10, p.calculateEndGamePrestige());
    }

    @Test
    void threeArtistsScoresTen() {
        Player p = new Player("p", Color.RED);
        for (int i = 0; i < 3; i++)
            p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        // 3 artists → 1 complete pair → 10 PP
        assertEquals(10, p.calculateEndGamePrestige());
    }

    @Test
    void fourArtistsScoresTwenty() {
        Player p = new Player("p", Color.RED);
        for (int i = 0; i < 4; i++)
            p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        assertEquals(20, p.calculateEndGamePrestige());
    }

    @Test
    void noArtistsScoresZero() {
        Player p = new Player("p", Color.RED);
        assertEquals(0, p.calculateEndGamePrestige());
    }
}
