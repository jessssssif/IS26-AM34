package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.character.*;
import it.polimi.ingsw.game.model.cards.events.*;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that each building card produces the correct in-game effect
 * when owned by a player. Each test sets up a minimal tribe, acquires
 * the building, and checks that the rulebook effect fires correctly.
 */
class BuildingOwnershipEffectTest {

    // ── HuntBoost ────────────────────────────────────────────────────────────

    @Test
    void huntBoostGrantsExtraPerHunter() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addBuildingCard(new HuntBoost(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 0));

        new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1).activateEffect(List.of(p), java.util.List.of());

        // 2 hunters × (1 base food) + 2 × (1 boost) = 4 food
        // 2 hunters × (1 base prestige) + 2 × (1 boost) = 4 prestige
        assertEquals(4, p.getFood());
        assertEquals(4, p.getPrestige());
    }

    // ── PaintingBoost ─────────────────────────────────────────────────────────

    @Test
    void paintingBoostGrantsFoodOnPaintingsWin() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addBuildingCard(new PaintingBoost(Era.I, CardType.BUILDING, BuildingName.PAINTING_BOOST, 0));

        new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2).activateEffect(List.of(p), java.util.List.of());

        assertEquals(6, p.getPrestige()); // 3 × 2 PP
        assertEquals(3, p.getFood());     // 1 food per artist
    }

    @Test
    void paintingBoostDoesNotApplyWhenLosingPaintings() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2)); // only 1 = at threshold = lose
        p.addBuildingCard(new PaintingBoost(Era.I, CardType.BUILDING, BuildingName.PAINTING_BOOST, 0));

        new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2).activateEffect(List.of(p), java.util.List.of());

        assertEquals(-3, p.getPrestige());
        assertEquals(0, p.getFood()); // no food when losing
    }

    // ── RitualShield ─────────────────────────────────────────────────────────

    @Test
    void ritualShieldPreventsPrestigeLossForLoser() {
        Player winner = new Player("w", Color.RED);
        Player loser  = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3));
        loser.addBuildingCard(new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 0));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 5, 4).activateEffect(List.of(winner, loser), java.util.List.of());

        assertEquals(5, winner.getPrestige());
        assertEquals(0, loser.getPrestige()); // shielded
    }

    // ── RitualBoost ──────────────────────────────────────────────────────────

    @Test
    void ritualBoostDoublesPrestigeWhenSoleWinner() {
        Player winner = new Player("w", Color.RED);
        Player loser  = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3));
        winner.addBuildingCard(new RitualBoost(Era.I, CardType.BUILDING, BuildingName.RITUAL_BOOST, 0));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 4, 1).activateEffect(List.of(winner, loser), java.util.List.of());

        assertEquals(8, winner.getPrestige()); // doubled: 4 × 2
        assertEquals(-1, loser.getPrestige());
    }

    // ── ShamanDominance ───────────────────────────────────────────────────────

    @Test
    void shamanDominanceAddsThreeVirtualStarsToRitual() {
        Player boosted = new Player("b", Color.RED);
        Player plain   = new Player("p", Color.BLUE);
        boosted.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1)); // 1 real star
        boosted.addBuildingCard(new ShamanDominance(Era.I, CardType.BUILDING, BuildingName.SHAMAN_DOMINANCE, 0)); // +3
        // boosted has 4 total stars; plain has 0 → boosted wins

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 3, 2).activateEffect(List.of(boosted, plain), java.util.List.of());

        assertEquals(3, boosted.getPrestige());
        assertEquals(-2, plain.getPrestige());
    }

    // ── DiscountSustentance ───────────────────────────────────────────────────

    @Test
    void discountSustentanceReducesCostPerTarget() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        // 3 characters; 2 artists → discount = 2 → net cost = 1 food
        p.addBuildingCard(new DiscountSustentance(Era.I, CardType.BUILDING,
                BuildingName.DISCOUNT_SUSTENTANCE, 0, CharacterCard::isArtist));
        // p has 0 food: 1 still unfed

        new Sustentance(Era.I, CardType.EVENT,EventCardType.SUSTENANCE, 2).activateEffect(List.of(p), java.util.List.of());

        assertEquals(0, p.getFood());
        assertEquals(-2, p.getPrestige()); // 1 unfed × 2 PP
    }

    // ── InvertorPair ────────────────────────────────────────────────────────

    @Test
    void invertorPairGrantsFoodOnMatchingPair() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new InventorPair(Era.I, CardType.BUILDING, BuildingName.INVENTOR_PAIR, 0, 3));

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.DOLL));
        assertEquals(0, p.getFood()); // first of icon, no pair yet

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.DOLL));
        assertEquals(3, p.getFood()); // pair complete → +3 food
    }

    // ── Set6Characters ──────────────────────────────────────────────────────

    @Test
    void set6CharactersGrantsFoodOnCompletingFullTribeSet() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new Set6Characters(Era.I, CardType.BUILDING, BuildingName.SET6CHARACTER, 0, 5));

        for (CharacterType t : CharacterType.values()) {
            p.addCharacterCard(new TestCharacter(t));
        }

        assertEquals(5, p.getFood()); // one complete set → 5 food
    }

    // ── EndingBoost ─────────────────────────────────────────────────────────

    @Test
    void endingBoostDoublesConstructorEndGamePP() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 4)); // 4 end-game PP
        p.addBuildingCard(new EndingBoost(Era.I, CardType.BUILDING, BuildingName.ENDING_BOOST, 0));

        // Characters: constructor gives 4 PP via getEndGamePrestige
        // EndingBoost adds another 4 (mirrors constructor total)
        int total = p.calculateEndGamePrestige();
        assertEquals(8, total); // 4 + 4
    }

    // ── SetEndingPoints ─────────────────────────────────────────────────────

    @Test
    void setEndingPointsAlwaysContributes25PPAtEndGame() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new SetEndingPoints(Era.I, CardType.BUILDING, BuildingName.SET_ENDING_POINTS, 0));

        assertEquals(25, p.calculateEndGamePrestige());
    }

    // ── EndingCharacters ────────────────────────────────────────────────────

    @Test
    void endingCharactersScoresPerMatchingType() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addBuildingCard(new EndingCharacters(Era.I, CardType.BUILDING,
                BuildingName.ENDING_CHARACTERS, 0, 2, CharacterCard::isHunter, "HUNTER"));

        // 3 hunters × 2 PP each = 6 PP from EndingCharacters
        assertEquals(6, p.calculateEndGamePrestige());
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private static final class TestCharacter extends CharacterCard {
        TestCharacter(CharacterType type) { super(Era.I, CardType.CHARACTER, type, 2); }
    }
}
