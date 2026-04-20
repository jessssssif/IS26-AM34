package it.polimi.ingsw.game.model;

import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.character.Shaman;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerResourceTest {

    // ── Food ─────────────────────────────────────────────────────────────────
    @Test
    void removeFoodClampsAtZero() {
        Player p = new Player("p", Color.RED);
        p.addFood(3);
        p.removeFood(10);
        assertEquals(0, p.getFood());
    }

    @Test
    void addFoodAccumulates() {
        Player p = new Player("p", Color.RED);
        p.addFood(2);
        p.addFood(3);
        assertEquals(5, p.getFood());
    }

    // ── Prestige ─────────────────────────────────────────────────────────────

    @Test
    void prestigeCanGoNegative() {
        Player p = new Player("p", Color.RED);
        p.removePrestige(5);
        assertEquals(-5, p.getPrestige());
    }

    @Test
    void addAndRemovePrestigeAreSymmetric() {
        Player p = new Player("p", Color.RED);
        p.addPrestige(10);
        p.removePrestige(4);
        assertEquals(6, p.getPrestige());
    }

    // ── Hunter meal bonus ─────────────────────────────────────────────────────

    @Test
    void hunterWithMealIconGrantsFoodPerHunterInTribe() {
        Player p = new Player("p", Color.BLUE);
        // addCharacterCard doesn't call activateOnPickEffect — that's PlayerController's job.
        Hunter h1 = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Hunter h2 = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Hunter h3 = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, true);
        p.addCharacterCard(h1); h1.activateOnPickEffect(p); // no meal → no food
        p.addCharacterCard(h2); h2.activateOnPickEffect(p); // no meal → no food
        p.addCharacterCard(h3); h3.activateOnPickEffect(p); // meal=true → 3 food (3 hunters)
        assertEquals(3, p.getFood()); // 3 hunters × 1 food
    }

    @Test
    void hunterWithoutMealIconGivesNoFood() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        assertEquals(0, p.getFood());
    }

    // ── Shaman stars ─────────────────────────────────────────────────────────

    @Test
    void countShamanStarsSumsAllShamansInTribe() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 2));
        p.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 3));
        assertEquals(5, p.countShamanStars());
    }

    @Test
    void countShamanStarsIsZeroWithNoShamans() {
        Player p = new Player("p", Color.RED);
        assertEquals(0, p.countShamanStars());
    }

    // ── Character type counting via polymorphic predicates ───────────────────

    @Test
    void characterTypeCountingViaPolymorphicPredicates() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        p.addCharacterCard(new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, 1));

        long hunters = p.getCharacterDeque().stream().filter(CharacterCard::isHunter).count();
        long shamans = p.getCharacterDeque().stream().filter(CharacterCard::isShaman).count();
        long artists = p.getCharacterDeque().stream().filter(CharacterCard::isArtist).count();

        assertEquals(2, hunters);
        assertEquals(1, shamans);
        assertEquals(0, artists);
    }
}