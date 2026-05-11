package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.character.Inventor;
import it.polimi.ingsw.game.model.cards.character.Picker;
import it.polimi.ingsw.game.model.cards.character.Shaman;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.InventorIcon;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.CardViewBuilder;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Data-layer tests for every {@link BuildingCard} subclass.
 *
 * <p>Three concerns are covered here:
 * <ol>
 *   <li><b>Constructor variants</b> — the 4-arg ctor must default
 *       {@code basePrestige} to 0; the 5-arg variant must store and
 *       expose the value through both {@code getBasePrestige} and
 *       {@code calculateEndGamePrestige}.</li>
 *   <li><b>Per-subclass getter sanity</b> — every concrete Building
 *       constructs without exception and exposes its parameters.</li>
 *   <li><b>{@code CardView} extras</b> — {@code cost} is always
 *       present, {@code basePrestige} appears only when non-zero,
 *       per-subclass fields ({@code foodPerSet}, {@code foodPerPair},
 *       {@code prestigePerCharacter}, {@code targetType}) appear when
 *       applicable. Top-level {@code food} and {@code prestige} are
 *       intentionally null for buildings.</li>
 * </ol>
 *
 * <p>Consolidated from {@code BuildingCardBasePrestigeTest},
 * {@code AdditionalBuildingsTest}, {@code BuildingExtrasViewTest},
 * {@code ShamanDominanceTest}, {@code TotemBonusTest} (the last two
 * were exact duplicates of getter cases already here).
 */
class BuildingDataAndViewTest {

    // ═══════════════════════════════════════════════════════════════════
    // 1. CONSTRUCTOR VARIANTS / basePrestige semantics
    // ═══════════════════════════════════════════════════════════════════

    @Test
    void fourArgConstructorDefaultsBasePrestigeToZero() {
        TotemBonus b = new TotemBonus(Era.I, CardType.BUILDING, BuildingName.TOTEM_BONUS, 2);
        assertEquals(0, b.getBasePrestige());
        assertEquals(0, b.calculateEndGamePrestige(new Player("p", Color.RED)));
    }

    @Test
    void fiveArgConstructorStoresBasePrestige() {
        TotemBonus b = new TotemBonus(Era.I, CardType.BUILDING, BuildingName.TOTEM_BONUS, 2, 3);
        assertEquals(3, b.getBasePrestige());
        assertEquals(3, b.calculateEndGamePrestige(new Player("p", Color.RED)));
    }

    @Test
    void endingCharactersSumsBasePrestigeAndPerCharacterPP() {
        // Mirrors rulebook example (page 7): 8 PP printed + 3 PP per Hunter × 5 = 23
        Player p = new Player("p", Color.RED);
        for (int i = 0; i < 5; i++) {
            p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        }
        EndingCharacters ec = new EndingCharacters(
                Era.III, CardType.BUILDING, BuildingName.ENDING_CHARACTERS, 4,
                3, CharacterCard::isHunter, "HUNTER", 8);
        assertEquals(8 + 5 * 3, ec.calculateEndGamePrestige(p));
    }

    @Test
    void endingBoostSumsBaseAndConstructorPP() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 3));
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 4));

        EndingBoost eb = new EndingBoost(Era.II, CardType.BUILDING, BuildingName.ENDING_BOOST, 4, 5);
        assertEquals(5 + (3 + 4), eb.calculateEndGamePrestige(p));
    }

    @Test
    void ending6CharacterSumsBasePrestigeAndCompletedSets() {
        Player p = new Player("p", Color.RED);
        // One complete set of 6 → 6 PP from effect, plus basePrestige=2
        for (CharacterType t : CharacterType.values()) {
            switch (t) {
                case HUNTER ->
                        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, t, 2, false));
                case ARTIST ->
                        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, t, 2));
                case CONSTRUCTOR ->
                        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, t, 2, 0, 0));
                case INVENTOR ->
                        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, t, 2, InventorIcon.BREAD));
                case PICKER ->
                        p.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, t, 2, 3));
                case SHAMAN ->
                        p.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, t, 2, 1));
            }
        }
        Ending6Character e6 = new Ending6Character(Era.III, CardType.BUILDING,
                BuildingName.ENDING6CHARACTER, 5, 2);
        assertEquals(2 + 6, e6.calculateEndGamePrestige(p));
    }

    @Test
    void setEndingPointsHonoursExplicitBasePrestige() {
        Player p = new Player("p", Color.RED);
        SetEndingPoints sep = new SetEndingPoints(Era.III, CardType.BUILDING,
                BuildingName.SET_ENDING_POINTS, 6, 25);
        assertEquals(25, sep.calculateEndGamePrestige(p));
        assertEquals(25, sep.getBasePrestige());
    }

    @Test
    void legacyConstructorStillProduces25() {
        // The legacy 4-arg path falls back to ConfigLoader (default 25).
        Player p = new Player("p", Color.RED);
        SetEndingPoints sep = new SetEndingPoints(Era.I, CardType.BUILDING,
                BuildingName.SET_ENDING_POINTS, 0);
        assertEquals(25, sep.calculateEndGamePrestige(p));
    }

    // ═══════════════════════════════════════════════════════════════════
    // 2. PER-SUBCLASS GETTER SMOKE TESTS
    //    Every concrete Building constructs and exposes its config.
    // ═══════════════════════════════════════════════════════════════════

    @Test
    void ritualBoostAppliesDoubleOnlyToSoleWinner() {
        RitualBoost rb = new RitualBoost(Era.II, CardType.BUILDING, BuildingName.RITUAL_BOOST, 3);
        assertEquals(20, rb.applyRitualBoost(10, true));
        assertEquals(10, rb.applyRitualBoost(10, false));
    }

    @Test
    void ending6CharacterStartsWithZeroSetsComputed() {
        Ending6Character e6c = new Ending6Character(
                Era.III, CardType.BUILDING, BuildingName.ENDING6CHARACTER, 5);
        assertEquals(0, e6c.getLastComputedSets());
    }

    @Test
    void set6CharactersExposesFoodPerSet() {
        Set6Characters s6c = new Set6Characters(
                Era.I, CardType.BUILDING, BuildingName.SET6CHARACTER, 3, 5);
        assertEquals(5, s6c.getFood());
    }

    @Test
    void setEndingPointsUsesConfigBonusInLegacyConstructor() {
        SetEndingPoints sep = new SetEndingPoints(
                Era.III, CardType.BUILDING, BuildingName.SET_ENDING_POINTS, 6);
        assertEquals(ConfigLoader.getInt("flat.prestige.bonus", 25),
                sep.calculateEndGamePrestige(new Player("test", null)));
    }

    @Test
    void endingCharactersReturnsZeroOnEmptyTribe() {
        EndingCharacters ec = new EndingCharacters(
                Era.III, CardType.BUILDING, BuildingName.ENDING_CHARACTERS, 4,
                3, CharacterCard::isHunter, "HUNTER");
        assertEquals(0, ec.calculateEndGamePrestige(new Player("test", null)));
    }

    @Test
    void endingBoostReturnsZeroWithoutConstructors() {
        EndingBoost eb = new EndingBoost(Era.II, CardType.BUILDING, BuildingName.ENDING_BOOST, 4);
        assertEquals(0, eb.calculateEndGamePrestige(new Player("test", null)));
    }

    @Test
    void discountSustentanceReturnsZeroOnEmptyCardList() {
        DiscountSustentance ds = new DiscountSustentance(
                Era.I, CardType.BUILDING, BuildingName.DISCOUNT_SUSTENTANCE, 2,
                CharacterCard::isArtist);
        List<CharacterCard> cards = new ArrayList<>();
        assertEquals(0, ds.getSustentanceDiscount(cards));
    }

    @Test
    void huntBoostExposesConfiguredFoodAndPrestigeBonus() {
        HuntBoost hb = new HuntBoost(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 4);
        assertEquals(ConfigLoader.getInt("hunt.food.bonus", 1), hb.getHuntFoodBonus());
        assertEquals(ConfigLoader.getInt("hunt.prestige.bonus", 1), hb.getHuntPrestigeBonus());
    }

    @Test
    void totemBonusExposesExtraFoodBonus() {
        TotemBonus tb = new TotemBonus(Era.I, CardType.BUILDING, BuildingName.TOTEM_BONUS, 2);
        assertEquals(ConfigLoader.getInt("totem.extra.food", 1), tb.getTotemBonusExtraFood());
    }

    @Test
    void paintingBoostExposesFoodPerArtist() {
        PaintingBoost pb = new PaintingBoost(Era.II, CardType.BUILDING, BuildingName.PAINTING_BOOST, 3);
        assertEquals(ConfigLoader.getInt("painting.food.per.artist", 1), pb.getPaintingFoodPerArtist());
    }

    @Test
    void shamanDominanceExposesStarBonus() {
        ShamanDominance sd = new ShamanDominance(Era.II, CardType.BUILDING, BuildingName.SHAMAN_DOMINANCE, 4);
        assertEquals(ConfigLoader.getInt("shaman.star.bonus", 3), sd.getShamanStarBonus());
    }

    @Test
    void ritualShieldSelfIdentifiesAsRitualShield() {
        RitualShield rs = new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
        assertTrue(rs.isRitualShield());
    }

    @Test
    void invertorPairExposesFoodPerPair() {
        InventorPair ip = new InventorPair(Era.I, CardType.BUILDING, BuildingName.INVENTOR_PAIR, 2, 3);
        assertEquals(3, ip.getFood());
    }

    // ═══════════════════════════════════════════════════════════════════
    // 3. CardView EXTRAS — what the UI receives
    // ═══════════════════════════════════════════════════════════════════

    @Test
    void totemBonusExtrasContainCostButHideZeroBasePrestige() {
        BuildingCard b = new TotemBonus(Era.I, CardType.BUILDING, BuildingName.TOTEM_BONUS, 2);
        CardView view = CardViewBuilder.fromCard(b);
        Map<String, String> extras = view.extras();

        assertEquals("BUILDING", view.kind());
        assertEquals("TOTEM_BONUS", view.name());
        assertEquals("I", view.era());
        assertEquals("2", extras.get("cost"));
        assertFalse(extras.containsKey("basePrestige"),
                "basePrestige=0 must not appear in extras");
    }

    @Test
    void totemBonusExtrasContainBasePrestigeWhenSet() {
        BuildingCard b = new TotemBonus(Era.I, CardType.BUILDING, BuildingName.TOTEM_BONUS, 2, 4);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("4", extras.get("basePrestige"));
    }

    @Test
    void set6CharactersExtrasContainFoodPerSet() {
        BuildingCard b = new Set6Characters(Era.I, CardType.BUILDING, BuildingName.SET6CHARACTER, 3, 5);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("3", extras.get("cost"));
        assertEquals("5", extras.get("foodPerSet"));
    }

    @Test
    void invertorPairExtrasContainFoodPerPair() {
        BuildingCard b = new InventorPair(Era.I, CardType.BUILDING, BuildingName.INVENTOR_PAIR, 2, 3);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("2", extras.get("cost"));
        assertEquals("3", extras.get("foodPerPair"));
    }

    @Test
    void endingCharactersExtrasContainPerCharacterPPAndTargetType() {
        BuildingCard b = new EndingCharacters(Era.III, CardType.BUILDING,
                BuildingName.ENDING_CHARACTERS, 4,
                3, CharacterCard::isHunter, "HUNTER", 8);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();

        assertEquals("4", extras.get("cost"));
        assertEquals("8", extras.get("basePrestige"));
        assertEquals("3", extras.get("prestigePerCharacter"));
        assertEquals("HUNTER", extras.get("targetType"));
    }

    @Test
    void discountSustentanceExtrasContainTargetType() {
        BuildingCard b = new DiscountSustentance(Era.I, CardType.BUILDING,
                BuildingName.DISCOUNT_SUSTENTANCE, 2,
                CharacterCard::isArtist, "ARTIST");
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("ARTIST", extras.get("targetType"));
    }

    @Test
    void discountSustentanceWithoutLabelOmitsTargetTypeExtra() {
        // Legacy 5-arg constructor — tests that don't carry targetType.
        BuildingCard b = new DiscountSustentance(Era.I, CardType.BUILDING,
                BuildingName.DISCOUNT_SUSTENTANCE, 2,
                CharacterCard::isArtist);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertFalse(extras.containsKey("targetType"));
    }

    @Test
    void setEndingPointsExtrasContainBasePrestige() {
        BuildingCard b = new SetEndingPoints(Era.III, CardType.BUILDING,
                BuildingName.SET_ENDING_POINTS, 6, 25);
        Map<String, String> extras = CardViewBuilder.fromCard(b).extras();
        assertEquals("25", extras.get("basePrestige"));
    }

    @Test
    void buildingCardViewHasNullTopLevelFoodAndPrestige() {
        // Per BuildingCard javadoc: top-level food/prestige are intentionally null
        BuildingCard b = new Set6Characters(Era.I, CardType.BUILDING,
                BuildingName.SET6CHARACTER, 3, 5, 2);
        CardView view = CardViewBuilder.fromCard(b);
        assertNull(view.food());
        assertNull(view.prestige());
    }
}
