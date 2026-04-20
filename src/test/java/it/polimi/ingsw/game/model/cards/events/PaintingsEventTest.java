package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.buildings.PaintingBoost;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaintingsEventTest {
    @Test
    void belowOrEqualThresholdLosesPrestige() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));

        Paintings paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), null);

        assertEquals(-3, p.getPrestige());
        assertEquals(0, p.getFood());
    }

    @Test
    void aboveThresholdGainsPrestigePerArtistAndPaintingBoostFood() {
        Player p = new Player("p", Color.BLUE);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addBuildingCard(new PaintingBoost(Era.I, CardType.BUILDING, BuildingName.PAINTING_BOOST, 0));

        Paintings paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), null);

        assertEquals(6, p.getPrestige());
        assertEquals(3, p.getFood());
    }
}
