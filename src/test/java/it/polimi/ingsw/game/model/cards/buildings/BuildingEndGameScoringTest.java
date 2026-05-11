package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.controller.listener.PlayerListener;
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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-game scoring tests for buildings.
 *
 * <p>Every test exercises {@code calculateEndGamePrestige} (directly
 * on the building, or via {@code Player.calculateEndGamePrestige}
 * which sums the contributions from every owned building plus
 * character-based bonuses).
 *
 * <p>Three groups of tests live here:
 * <ul>
 *   <li><b>Per-building end-game contribution</b> — SetEndingPoints,
 *       EndingCharacters, EndingBoost, RitualBoost/RitualShield
 *       getters used at end-game</li>
 *   <li><b>Ending6Character</b> — counts complete 6-type sets in the
 *       whole tribe at end-game (unlike Set6Characters which only
 *       rewards post-acquisition completions)</li>
 *   <li><b>Full flow</b> — multi-building player computes total and
 *       fires the {@code onEndGameBuildingEffectComputed} listener
 *       once per scoring building</li>
 * </ul>
 *
 * <p>Consolidated from {@code BuildingEndGamePrestigeTest},
 * {@code Ending6CharacterTest}, {@code EndgameBuildingsFlowTest},
 * plus the end-game cases formerly in {@code BuildingOwnershipEffectTest}.
 */
class BuildingEndGameScoringTest {

    // ═══════════════════════════════════════════════════════════════════
    // 1. PER-BUILDING END-GAME CONTRIBUTION
    // ═══════════════════════════════════════════════════════════════════

    @Test
    void setEndingPointsAlwaysGives25PP() {
        Player p = new Player("p", Color.RED);
        SetEndingPoints b = new SetEndingPoints(Era.I, CardType.BUILDING,
                BuildingName.SET_ENDING_POINTS, 0);
        assertEquals(25, b.calculateEndGamePrestige(p));
    }

    @Test
    void setEndingPointsContributes25EvenViaPlayerScoring() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new SetEndingPoints(Era.I, CardType.BUILDING,
                BuildingName.SET_ENDING_POINTS, 0));

        assertEquals(25, p.calculateEndGamePrestige());
    }

    @Test
    void endingCharactersScoresPPPerMatchingCharacter() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 0));
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 0));

        EndingCharacters b = new EndingCharacters(Era.I, CardType.BUILDING,
                BuildingName.ENDING_CHARACTERS, 0,
                3, CharacterCard::isConstructor, "CONSTRUCTOR");
        assertEquals(6, b.calculateEndGamePrestige(p));
    }

    @Test
    void endingCharactersScoresZeroWhenNoMatchingCharacter() {
        Player p = new Player("p", Color.RED);
        EndingCharacters b = new EndingCharacters(Era.I, CardType.BUILDING,
                BuildingName.ENDING_CHARACTERS, 0,
                5, CharacterCard::isHunter, "HUNTER");
        assertEquals(0, b.calculateEndGamePrestige(p));
    }

    @Test
    void endingCharactersContributesViaPlayerScoring() {
        Player p = new Player("p", Color.RED);
        for (int i = 0; i < 3; i++) {
            p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        }
        p.addBuildingCard(new EndingCharacters(Era.I, CardType.BUILDING,
                BuildingName.ENDING_CHARACTERS, 0, 2, CharacterCard::isHunter, "HUNTER"));

        // 3 hunters × 2 PP each = 6 PP from EndingCharacters
        assertEquals(6, p.calculateEndGamePrestige());
    }

    @Test
    void endingBoostSumsConstructorEndGamePP() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 3));
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 4));

        EndingBoost b = new EndingBoost(Era.I, CardType.BUILDING, BuildingName.ENDING_BOOST, 0);
        assertEquals(7, b.calculateEndGamePrestige(p));
    }

    @Test
    void endingBoostIsZeroWithNoConstructors() {
        Player p = new Player("p", Color.RED);
        EndingBoost b = new EndingBoost(Era.I, CardType.BUILDING, BuildingName.ENDING_BOOST, 0);
        assertEquals(0, b.calculateEndGamePrestige(p));
    }

    @Test
    void endingBoostDoublesConstructorPPViaPlayerScoring() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 4));
        p.addBuildingCard(new EndingBoost(Era.I, CardType.BUILDING, BuildingName.ENDING_BOOST, 0));

        // Constructor: 4 PP via getEndGamePrestige + EndingBoost: 4 (mirrors) = 8
        assertEquals(8, p.calculateEndGamePrestige());
    }

    @Test
    void ritualShieldIdentifiesItself() {
        RitualShield b = new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 0);
        assertTrue(b.isRitualShield());
    }

    @Test
    void genericBuildingIsNotARitualShield() {
        SetEndingPoints b = new SetEndingPoints(Era.I, CardType.BUILDING,
                BuildingName.SET_ENDING_POINTS, 0);
        assertFalse(b.isRitualShield());
    }

    @Test
    void ritualBoostDoublesPrestigeOnlyForSoleWinner() {
        RitualBoost b = new RitualBoost(Era.I, CardType.BUILDING, BuildingName.RITUAL_BOOST, 0);
        assertEquals(6, b.applyRitualBoost(3, true));
        assertEquals(3, b.applyRitualBoost(3, false));
    }

    // ═══════════════════════════════════════════════════════════════════
    // 2. Ending6Character — counts complete 6-type sets at end game
    //    (unlike Set6Characters which only fires post-acquisition)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    void ending6CharacterCountsAllTribeSetsIncludingPreAcquisition() {
        Player player = new Player("alice", Color.RED);
        addFullCharacterSet(player); // 6 chars: 1 of each type

        Ending6Character ending6 = new Ending6Character(Era.I, CardType.BUILDING,
                BuildingName.ENDING6CHARACTER, 0);
        player.addBuildingCard(ending6);

        // 1 set already present → 6 PP
        assertEquals(6, ending6.calculateEndGamePrestige(player));
        assertEquals(1, ending6.getLastComputedSets());

        addFullCharacterSet(player); // now 2 complete sets
        assertEquals(12, ending6.calculateEndGamePrestige(player));
        assertEquals(2, ending6.getLastComputedSets());

        addFullCharacterSet(player); // now 3 complete sets
        assertEquals(18, ending6.calculateEndGamePrestige(player));
        assertEquals(3, ending6.getLastComputedSets());
    }

    @Test
    void ending6CharacterGivesZeroWhenNoCompleteSet() {
        Player player = new Player("bob", Color.BLUE);
        // 5 types: missing PICKER → no complete set
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        player.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));
        player.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 1, 2));
        player.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BREAD));

        Ending6Character ending6 = new Ending6Character(Era.I, CardType.BUILDING,
                BuildingName.ENDING6CHARACTER, 0);
        player.addBuildingCard(ending6);

        assertEquals(0, ending6.calculateEndGamePrestige(player));
    }

    // ═══════════════════════════════════════════════════════════════════
    // 3. FULL END-GAME FLOW — multiple buildings + listener notification
    // ═══════════════════════════════════════════════════════════════════

    /**
     * Full end-game scoring flow:
     * <ul>
     *   <li>2 Constructors (prestige=3, prestige=4) → 7 PP from characters</li>
     *   <li>2 Artists → 10 PP (1 pair × 10)</li>
     *   <li>2 Hunters → 0 end-game PP</li>
     *   <li>EndingBoost → +7 PP (mirrors constructor total)</li>
     *   <li>EndingCharacters (HUNTER × 2) → +4 PP (2 × 2 PP per hunter)</li>
     *   <li>SetEndingPoints → +25 PP</li>
     * </ul>
     * Total: 17 + 7 + 4 + 25 = 53. Also: the
     * {@code onEndGameBuildingEffectComputed} listener must fire once
     * per scoring building (3 in this scenario).
     */
    @Test
    void multiBuildingFlowComputesTotalAndFiresListenerOncePerBuilding() {
        Player player = new Player("eve", Color.YELLOW);
        CountingListener listener = new CountingListener();
        player.addListener(listener);

        player.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 3));
        player.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 4));
        player.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));

        player.addBuildingCard(new EndingBoost(Era.I, CardType.BUILDING, BuildingName.ENDING_BOOST, 0));
        player.addBuildingCard(new EndingCharacters(Era.I, CardType.BUILDING,
                BuildingName.ENDING_CHARACTERS, 0,
                2, CharacterCard::isHunter, "HUNTER"));
        player.addBuildingCard(new SetEndingPoints(Era.I, CardType.BUILDING,
                BuildingName.SET_ENDING_POINTS, 0));

        int total = player.calculateEndGamePrestige();

        assertEquals(53, total);
        assertEquals(3, listener.endgameBuildingEvents);
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private static void addFullCharacterSet(Player player) {
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        player.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));
        player.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        player.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 1, 2));
        player.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BREAD));
        player.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
    }

    private static final class CountingListener implements PlayerListener {
        int endgameBuildingEvents = 0;

        @Override public void onCharacterCardAdded(Player player, CharacterCard card) { }
        @Override public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) { }
        @Override public void onFoodChanged(Player player, int newFood) { }
        @Override public void onPrestigeChanged(Player player, int newPrestige) { }

        @Override
        public void onEndGameBuildingEffectComputed(Player player, BuildingCard building, int computedPrestige) {
            endgameBuildingEvents++;
        }
    }
}
