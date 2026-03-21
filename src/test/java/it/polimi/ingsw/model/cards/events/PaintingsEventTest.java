package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.buildings.PaintingBoost;
import it.polimi.ingsw.model.cards.character.Artist;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaintingsEventTest {

    @Test
    void belowOrEqualThresholdLosesPrestige() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));

        Paintings paintings = new Paintings(CardType.EVENT, Era.I, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), null);

        assertEquals(-3, p.getPrestige());
        assertEquals(0, p.getFood());
    }

    @Test
    void aboveThresholdGainsPrestigePerArtistAndPaintingBoostFood() {
        Player p = new Player("p", Color.BLUE);
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(CardType.CHARACTER, Era.I, CharacterType.ARTIST, 2));
        p.addBuildingCard(new PaintingBoost(CardType.BUILDING, Era.I, BuildingName.PAINTING_BOOST, 0));

        Paintings paintings = new Paintings(CardType.EVENT, Era.I, EventCardType.PAINTINGS, 1, 3, 2);
        paintings.activateEffect(List.of(p), null);

        assertEquals(6, p.getPrestige()); // 3 artists * 2
        assertEquals(3, p.getFood());     // 1 food per artist from PaintingBoost
    }
}
