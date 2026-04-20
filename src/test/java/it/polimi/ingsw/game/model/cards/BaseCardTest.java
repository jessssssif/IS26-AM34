package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

public class BaseCardTest {

    @Test
    public void testBaseBuildingCardDefaults() {
        BuildingCard bc = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
        Player p = new Player("test", null);
        
        // Call all default methods for coverage
        bc.activateOnPickEffect(p);
        bc.onCharacterAdded(p, null);
        bc.onBuildingAdded(p);
        assertEquals(0, bc.calculateEndGamePrestige(p));
        assertEquals(0, bc.getHuntFoodBonus());
        assertEquals(0, bc.getHuntPrestigeBonus());
        assertEquals(0, bc.getShamanStarBonus());
        assertFalse(bc.isRitualShield());
        assertEquals(10, bc.applyRitualBoost(10, true));
        assertEquals(0, bc.getPaintingFoodPerArtist());
        assertEquals(0, bc.getSustentanceDiscount(new ArrayList<>()));
        assertEquals(0, bc.getTotemBonusExtraFood());
        bc.extraPickCard(p, null);
        
        assertTrue(bc.isBuildingCard());
        assertFalse(bc.isCharacterCard());
        assertFalse(bc.isEventCard());
        assertEquals(3, bc.getCost());
        assertEquals("RITUAL_SHIELD", bc.toString());
    }

    @Test
    public void testPaintingsGetters() {
        it.polimi.ingsw.game.model.cards.events.Paintings p = new it.polimi.ingsw.game.model.cards.events.Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        assertEquals(1, p.getMaxArtists());
        assertEquals(3, p.getPrestigeLoss());
        assertEquals(2, p.getPrestigeGain());
    }

    @Test
    public void testSustentanceGetters() {
        it.polimi.ingsw.game.model.cards.events.Sustentance s = new it.polimi.ingsw.game.model.cards.events.Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 2);
        assertEquals(2, s.getPointLostPerCharacter());
        assertEquals(101, s.getPriority());
    }

    @Test
    public void testHuntGetters() {
        it.polimi.ingsw.game.model.cards.events.Hunt h = new it.polimi.ingsw.game.model.cards.events.Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 2);
        assertEquals(2, h.getPrestige());
    }

    @Test
    public void testRitualGetters() {
        it.polimi.ingsw.game.model.cards.events.Ritual r = new it.polimi.ingsw.game.model.cards.events.Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 10, 5);
        assertEquals(10, r.getGainPrestige());
        assertEquals(5, r.getLosePrestige());
    }

    @Test
    public void testCardDefaultMethods() {
        Card card = new Card(Era.I, CardType.EVENT) {
            @Override
            public boolean isPickable(Player player) { return true; }
        };
        
        assertEquals(0, card.givesDiscountOnBuildingPurchase());
        assertFalse(card.isBuildingCard());
        assertFalse(card.isCharacterCard());
        assertFalse(card.isEventCard());
        assertEquals(CardType.EVENT, card.getCardType());
        assertEquals(Era.I, card.getEra());
        
        card.activateOnPickEffect(new Player("test", it.polimi.ingsw.game.model.enums.Color.RED)); // no-op
    }

    @Test
    public void testBaseEventCard() {
        EventCard ec = new EventCard(Era.I, CardType.EVENT, EventCardType.HUNT) {
            @Override
            public void activateEffect(java.util.List<Player> players, it.polimi.ingsw.game.controller.listener.DashBoardListener listener) {}
        };
        
        assertEquals(EventCardType.HUNT, ec.getEventCardType());
        assertEquals("HUNT", ec.toString());
        assertEquals(1, ec.getPriority());
        assertTrue(ec.isEventCard());
    }
}
