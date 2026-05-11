package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.buildings.PaintingBoost;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PaintingsEventTest {
    @Test
    void zeroArtistsLosesPrestige() {
        Player p = new Player("p", Color.RED);
        Paintings paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), java.util.List.of());
        assertEquals(-3, p.getPrestige());
    }

    @Test
    void atThresholdLosesPrestige() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        Paintings paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), java.util.List.of());
        assertEquals(-3, p.getPrestige());
    }

    @Test
    void aboveThresholdGainsPrestigePerArtist() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        Paintings paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), java.util.List.of());
        assertEquals(4, p.getPrestige());
    }

    @Test
    void paintingBoostGrantsFoodOnlyAboveThreshold() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addBuildingCard(new PaintingBoost(Era.I, CardType.BUILDING, BuildingName.PAINTING_BOOST, 0));

        Paintings paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), java.util.List.of());

        assertEquals(6, p.getPrestige());
        assertEquals(3, p.getFood());
    }

    @Test
    void paintingBoostDoesNotApplyWhenLosingPrestige() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addBuildingCard(new PaintingBoost(Era.I, CardType.BUILDING, BuildingName.PAINTING_BOOST, 0));

        Paintings paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), java.util.List.of());

        assertEquals(-3, p.getPrestige());
        assertEquals(0, p.getFood());
    }

    @Test
    void multiplePlayersResolvedIndependently() {
        Player winner = new Player("w", Color.RED);
        Player loser  = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        winner.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));

        Paintings paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(winner, loser), java.util.List.of());

        assertEquals(4, winner.getPrestige());
        assertEquals(-3, loser.getPrestige());
    }

    @Test
    void paintingsFieldsPreserved() {
        Paintings p = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 2, 5, 3);
        assertEquals(2, p.getPenaltyThreshold());
        assertEquals(5, p.getPrestigeLoss());
        assertEquals(3, p.getPrestigeGain());
    }
}
