package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.ConfigLoader;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

public class AdditionalBuildingsTest {
    @Test
    public void testRitualBoost() {
        RitualBoost rb = new RitualBoost(Era.II, CardType.BUILDING, BuildingName.RITUAL_BOOST, 3);
        assertEquals(20, rb.applyRitualBoost(10, true));
        assertEquals(10, rb.applyRitualBoost(10, false));
    }

    @Test
    public void testEnding6CharacterGetters() {
        Ending6Character e6c = new Ending6Character(Era.III, CardType.BUILDING, BuildingName.ENDING6CHARACTER, 5);
        assertEquals(0, e6c.getLastComputedSets());
    }

    @Test
    public void testSet6CharactersGetters() {
        Set6Characters s6c = new Set6Characters(Era.I, CardType.BUILDING, BuildingName.SET6CHARACTER, 3, 5);
        assertEquals(5, s6c.getFood());
    }

    @Test
    public void testSetEndingPoints() {
        SetEndingPoints sep = new SetEndingPoints(Era.III, CardType.BUILDING, BuildingName.SET_ENDING_POINTS, 6);
        assertEquals(ConfigLoader.getInt("flat.prestige.bonus", 25), sep.calculateEndGamePrestige(new Player("test", null)));
    }

    @Test
    public void testEndingCharacters() {
        EndingCharacters ec = new EndingCharacters(Era.III, CardType.BUILDING, BuildingName.ENDING_CHARACTERS, 4, 3, CharacterCard::isHunter, "HUNTER");
        Player p = new Player("test", null);
        assertEquals(0, ec.calculateEndGamePrestige(p));
    }

    @Test
    public void testEndingBoost() {
        EndingBoost eb = new EndingBoost(Era.II, CardType.BUILDING, BuildingName.ENDING_BOOST, 4);
        Player p = new Player("test", null);
        assertEquals(0, eb.calculateEndGamePrestige(p));
    }

    @Test
    public void testDiscountSustentance() {
        DiscountSustentance ds = new DiscountSustentance(Era.I, CardType.BUILDING, BuildingName.DISCOUNT_SUSTENTANCE, 2, CharacterCard::isArtist);
        List<CharacterCard> cards = new ArrayList<>();
        assertEquals(0, ds.getSustentanceDiscount(cards));
    }

    @Test
    public void testHuntBoost() {
        HuntBoost hb = new HuntBoost(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 4);
        assertEquals(ConfigLoader.getInt("hunt.food.bonus", 1), hb.getHuntFoodBonus());
        assertEquals(ConfigLoader.getInt("hunt.prestige.bonus", 1), hb.getHuntPrestigeBonus());
    }

    @Test
    public void testTotemBonus() {
        TotemBonus tb = new TotemBonus(Era.I, CardType.BUILDING, BuildingName.TOTEM_BONUS, 2);
        assertEquals(ConfigLoader.getInt("totem.extra.food", 1), tb.getTotemBonusExtraFood());
    }

    @Test
    public void testPaintingBoost() {
        PaintingBoost pb = new PaintingBoost(Era.II, CardType.BUILDING, BuildingName.PAINTING_BOOST, 3);
        assertEquals(ConfigLoader.getInt("painting.food.per.artist", 1), pb.getPaintingFoodPerArtist());
    }

    @Test
    public void testShamanDominance() {
        ShamanDominance sd = new ShamanDominance(Era.II, CardType.BUILDING, BuildingName.SHAMAN_DOMINANCE, 4);
        assertEquals(ConfigLoader.getInt("shaman.star.bonus", 0), sd.getShamanStarBonus());
    }

    @Test
    public void testRitualShield() {
        RitualShield rs = new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
        assertTrue(rs.isRitualShield());
    }

    @Test
    public void testInvertorPairGetters() {
        InventorPair ip = new InventorPair(Era.I, CardType.BUILDING, BuildingName.INVENTOR_PAIR, 2, 3);
        assertEquals(3, ip.getFood());
    }
}
