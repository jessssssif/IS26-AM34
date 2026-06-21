package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.character.Inventor;
import it.polimi.ingsw.game.model.cards.character.Shaman;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.cards.events.Paintings;
import it.polimi.ingsw.game.model.cards.events.Ritual;
import it.polimi.ingsw.game.model.cards.events.Sustentance;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import it.polimi.ingsw.game.model.enums.InventorIcon;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies in-game effects of each building, exercised when an
 * event resolves or when the tribe composition changes.
 *
 * <p>Two kinds of triggers are covered:
 * <ul>
 *   <li><b>Event-time</b> — Hunt/Paintings/Ritual/Sustentance activations
 *       observe owned buildings and modify food/prestige accordingly
 *       (HuntBoost, PaintingBoost, RitualShield, RitualBoost,
 *       ShamanDominance, DiscountSustentance).</li>
 *   <li><b>Tribe-change</b> — the building reacts when the player adds
 *       a character that completes a pattern (InventorPair on matching
 *       icons, Set6Characters on full 6-type set). Pre-acquisition
 *       state is NOT rewarded.</li>
 * </ul>
 *
 * <p>Consolidated from {@code BuildingOwnershipEffectTest} (event-time
 * effects), {@code InventorPairTest}, {@code Set6CharactersTest}
 * (acquisition triggers).
 */
class BuildingEffectsTest {

    // ═══════════════════════════════════════════════════════════════════
    // 1. EVENT-TIME EFFECTS
    // ═══════════════════════════════════════════════════════════════════

    @Test
    void huntBoostExtraFoodAndPPPerHunter() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addBuildingCard(new HuntBoost(Era.I, CardType.BUILDING, BuildingCardType.HUNT_BOOST, 0));

        new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1)
                .activateEffect(List.of(p), List.of());

        // 2 hunters × (1 base + 1 boost) for both food and prestige
        assertEquals(4, p.getFood());
        assertEquals(4, p.getPrestige());
    }

    @Test
    void paintingBoostFoodPerArtistOnWin() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addBuildingCard(new PaintingBoost(Era.I, CardType.BUILDING, BuildingCardType.PAINTING_BOOST, 0));

        new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2)
                .activateEffect(List.of(p), List.of());

        assertEquals(6, p.getPrestige()); // 3 × 2 PP
        assertEquals(3, p.getFood());     // 1 food per artist
    }

    @Test
    void paintingBoostSilentOnLoss() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2)); // 1 = at penalty threshold
        p.addBuildingCard(new PaintingBoost(Era.I, CardType.BUILDING, BuildingCardType.PAINTING_BOOST, 0));

        new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2)
                .activateEffect(List.of(p), List.of());

        assertEquals(-3, p.getPrestige());
        assertEquals(0, p.getFood()); // no food when losing
    }

    @Test
    void ritualShieldPreventsPPLoss() {
        Player winner = new Player("w", Color.RED);
        Player loser = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3));
        loser.addBuildingCard(new RitualShield(Era.I, CardType.BUILDING, BuildingCardType.RITUAL_SHIELD, 0));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 5, 4)
                .activateEffect(List.of(winner, loser), List.of());

        assertEquals(5, winner.getPrestige());
        assertEquals(0, loser.getPrestige()); // shielded
    }

    @Test
    void ritualBoostDoublesOnlyForSoleWinner() {
        Player winner = new Player("w", Color.RED);
        Player loser = new Player("l", Color.BLUE);
        winner.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3));
        winner.addBuildingCard(new RitualBoost(Era.I, CardType.BUILDING, BuildingCardType.RITUAL_BOOST, 0));

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 4, 1)
                .activateEffect(List.of(winner, loser), List.of());

        assertEquals(8, winner.getPrestige()); // doubled: 4 × 2
        assertEquals(-1, loser.getPrestige());
    }

    @Test
    void shamanDominanceAddsThreeStars() {
        Player boosted = new Player("b", Color.RED);
        Player plain = new Player("p", Color.BLUE);
        boosted.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1)); // 1 real star
        boosted.addBuildingCard(new ShamanDominance(Era.I, CardType.BUILDING, BuildingCardType.SHAMAN_DOMINANCE, 0));
        // boosted has 1+3=4 stars; plain has 0 → boosted wins

        new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 3, 2)
                .activateEffect(List.of(boosted, plain), List.of());

        assertEquals(3, boosted.getPrestige());
        assertEquals(-2, plain.getPrestige());
    }

    @Test
    void discountSustentanceReducesUnitCost() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2));
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        // 3 characters; 2 artists → discount = 2 → net cost = 1 food
        p.addBuildingCard(new DiscountSustentance(Era.I, CardType.BUILDING,
                BuildingCardType.DISCOUNT_SUSTENTANCE, 0, CharacterCard::isArtist));
        // p has 0 food: 1 still unfed

        new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 2)
                .activateEffect(List.of(p), List.of());

        assertEquals(0, p.getFood());
        assertEquals(-2, p.getPrestige()); // 1 unfed × 2 PP
    }

    @Test
    void discountSustentanceOnlyForTargetType() {
        // Standalone unit-style check on getSustentanceDiscount(...)
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 0));
        p.addCharacterCard(new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 0, 0));

        DiscountSustentance b = new DiscountSustentance(Era.I, CardType.BUILDING,
                BuildingCardType.DISCOUNT_SUSTENTANCE, 0, CharacterCard::isConstructor);
        assertEquals(2, b.getSustentanceDiscount(p.getCharacterDeque()));
    }

    // ═══════════════════════════════════════════════════════════════════
    // 2. ACQUISITION / TRIBE-CHANGE TRIGGERS — InventorPair
    // ═══════════════════════════════════════════════════════════════════

    @Test
    void inventorPairFoodOnPairCompletion() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new InventorPair(Era.I, CardType.BUILDING, BuildingCardType.INVENTOR_PAIR, 0, 3));

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        assertEquals(0, p.getFood()); // first of icon, no pair yet

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        assertEquals(3, p.getFood()); // pair complete → +3 food
    }

    @Test
    void inventorPairIgnoresDifferentIcons() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new InventorPair(Era.I, CardType.BUILDING, BuildingCardType.INVENTOR_PAIR, 0, 3));

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.DOLL));
        assertEquals(0, p.getFood());
    }

    @Test
    void inventorPairIgnoresPreOwnedPairs() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOWL));

        p.addBuildingCard(new InventorPair(Era.I, CardType.BUILDING, BuildingCardType.INVENTOR_PAIR, 0, 3));
        assertEquals(0, p.getFood());
    }

    @Test
    void inventorPairFreeForThirdSameIcon() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new InventorPair(Era.I, CardType.BUILDING, BuildingCardType.INVENTOR_PAIR, 0, 3));

        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BREAD));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BREAD));
        p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BREAD));
        assertEquals(3, p.getFood());
    }

    @Test
    void inventorPairFourSameIconRewardsTwoPairs() {
        // Every even-numbered Inventor of the same icon completes a new
        // pair (2nd → 1st pair, 4th → 2nd pair).
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new InventorPair(Era.I, CardType.BUILDING, BuildingCardType.INVENTOR_PAIR, 0, 3));

        for (int i = 0; i < 4; i++) {
            p.addCharacterCard(new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 2, InventorIcon.BOAT));
        }
        assertEquals(6, p.getFood()); // two pairs × 3 food
    }

    // ═══════════════════════════════════════════════════════════════════
    // 3. ACQUISITION / TRIBE-CHANGE TRIGGERS — Set6Characters
    // ═══════════════════════════════════════════════════════════════════

    @Test
    void set6CharsFoodOnFullSet() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new Set6Characters(Era.I, CardType.BUILDING, BuildingCardType.SET6CHARACTER, 0, 5));

        for (CharacterType t : CharacterType.values()) {
            p.addCharacterCard(new GenericCharacter(t));
        }
        assertEquals(5, p.getFood()); // one complete set → 5 food
    }

    @Test
    void set6CharsIgnoresPreExistingSet() {
        Player p = new Player("p", Color.RED);
        addFullSet(p);

        p.addBuildingCard(new Set6Characters(Era.I, CardType.BUILDING, BuildingCardType.SET6CHARACTER, 0, 5));
        assertEquals(0, p.getFood());
    }

    @Test
    void set6CharsFoodPerCompletedSet() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new Set6Characters(Era.I, CardType.BUILDING, BuildingCardType.SET6CHARACTER, 0, 5));

        addFullSet(p);
        addFullSet(p);
        assertEquals(10, p.getFood());
    }

    @Test
    void set6CharactersIgnoresPartialSet() {
        Player p = new Player("p", Color.RED);
        p.addBuildingCard(new Set6Characters(Era.I, CardType.BUILDING, BuildingCardType.SET6CHARACTER, 0, 5));

        // 5 different types, missing PICKER → not a set
        for (CharacterType t : new CharacterType[]{
                CharacterType.HUNTER, CharacterType.SHAMAN, CharacterType.ARTIST,
                CharacterType.CONSTRUCTOR, CharacterType.INVENTOR}) {
            p.addCharacterCard(new GenericCharacter(t));
        }
        assertEquals(0, p.getFood());
    }

    @Test
    void set6CharsRewardsCompletionOfPartialPreSet() {
        // Pre-acquisition: 5 distinct types (incomplete set, missing PICKER).
        // After acquisition we add the missing PICKER — the rule says only
        // sets ALREADY COMPLETE at acquisition are excluded, so this counts.
        Player p = new Player("p", Color.RED);
        for (CharacterType t : new CharacterType[]{
                CharacterType.HUNTER, CharacterType.SHAMAN, CharacterType.ARTIST,
                CharacterType.CONSTRUCTOR, CharacterType.INVENTOR}) {
            p.addCharacterCard(new GenericCharacter(t));
        }
        p.addBuildingCard(new Set6Characters(Era.I, CardType.BUILDING, BuildingCardType.SET6CHARACTER, 0, 5));
        assertEquals(0, p.getFood()); // pre-existing set is partial, no pre-reward

        p.addCharacterCard(new GenericCharacter(CharacterType.PICKER));
        assertEquals(5, p.getFood()); // first set completed post-acquisition → reward
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private static void addFullSet(Player p) {
        for (CharacterType t : CharacterType.values()) {
            p.addCharacterCard(new GenericCharacter(t));
        }
    }

    /** Lightweight CharacterCard for type-counting tests — doesn't override
     *  isArtist()/isHunter()/etc., so tests that rely on real subclasses
     *  must use {@link Artist}, {@link Hunter}, ... explicitly. */
    private static final class GenericCharacter extends CharacterCard {
        GenericCharacter(CharacterType type) { super(Era.I, CardType.CHARACTER, type, 2); }
    }
}
