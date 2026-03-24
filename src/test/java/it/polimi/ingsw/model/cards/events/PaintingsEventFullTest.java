package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.buildings.PaintingBoost;
import it.polimi.ingsw.model.cards.character.Artist;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PaintingsEventFullTest {

    @Test
    void zeroArtistsLosesPrestige() {
        Player p = new Player("p", Color.RED);
        // threshold 1 → 0 artists means <= threshold → lose 3 PP
        Paintings paintings = new Paintings(CardType.EVENT, Era.I, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), null);
        assertEquals(-3, p.getPrestige());
    }

    @Test
    void atThresholdLosesPrestige() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        // threshold 1 → 1 artist = threshold → lose
        Paintings paintings = new Paintings(CardType.EVENT, Era.I, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), null);
        assertEquals(-3, p.getPrestige());
    }

    @Test
    void aboveThresholdGainsPrestigePerArtist() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        // threshold 1 → 2 artists > threshold → gain 2×2 = 4 PP
        Paintings paintings = new Paintings(CardType.EVENT, Era.I, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), null);
        assertEquals(4, p.getPrestige());
    }

    @Test
    void paintingBoostGrantsOneFoodPerArtistOnlyAboveThreshold() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        p.addBuildingCard(new PaintingBoost(CardType.BUILDING, Era.I, BuildingName.PAINTING_BOOST, 0));

        Paintings paintings = new Paintings(CardType.EVENT, Era.I, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), null);

        assertEquals(6, p.getPrestige()); // 3 × 2
        assertEquals(3, p.getFood());     // 1 food per artist
    }

    @Test
    void paintingBoostDoesNotApplyWhenLosingPrestige() {
        Player p = new Player("p", Color.RED);
        // 1 artist, threshold 1 → loser → no food
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        p.addBuildingCard(new PaintingBoost(CardType.BUILDING, Era.I, BuildingName.PAINTING_BOOST, 0));

        Paintings paintings = new Paintings(CardType.EVENT, Era.I, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), null);

        assertEquals(-3, p.getPrestige());
        assertEquals(0, p.getFood()); // no food when losing
    }

    @Test
    void multiplePlayersResolvedIndependently() {
        Player winner = new Player("w", Color.RED);
        Player loser  = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        winner.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        // loser has 0 artists

        Paintings paintings = new Paintings(CardType.EVENT, Era.I, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(winner, loser), null);

        assertEquals(4, winner.getPrestige());
        assertEquals(-3, loser.getPrestige());
    }

    @Test
    void paintingsFieldsPreserved() {
        Paintings p = new Paintings(CardType.EVENT, Era.I, EventCardType.PAINTINGS, 2, 5, 3);
        assertEquals(2, p.getMaxArtists());
        assertEquals(5, p.getPrestigeLoss());
        assertEquals(3, p.getPrestigeGain());
    }
}
