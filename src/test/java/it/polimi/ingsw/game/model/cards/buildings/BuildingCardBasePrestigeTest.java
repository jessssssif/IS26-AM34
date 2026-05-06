package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.character.Inventor;
import it.polimi.ingsw.game.model.cards.character.Picker;
import it.polimi.ingsw.game.model.cards.character.Shaman;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.InventorIcon;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies the {@code basePrestige} field and its contribution to
 * {@link it.polimi.ingsw.game.model.cards.BuildingCard#calculateEndGamePrestige}
 * across the two BuildingCard constructors and several subclasses.
 *
 * <p>The 4-arg constructor must default {@code basePrestige} to 0 so
 * existing tests keep passing; the 5-arg variant sets the value and
 * subclasses with end-game effects must include it via
 * {@code super.calculateEndGamePrestige}.
 */
class BuildingCardBasePrestigeTest {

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
        // Mirrors the rulebook example (page 7): 8 PP printed + 3 PP per Hunter × 5 Hunters = 23
        Player p = new Player("p", Color.RED);
        for (int i = 0; i < 5; i++) {
            p.addCharacterCard(new Hunter(
                    Era.I, CardType.CHARACTER,
                    CharacterType.HUNTER, 2, false));
        }
        EndingCharacters ec = new EndingCharacters(
                Era.III, CardType.BUILDING, BuildingName.ENDING_CHARACTERS, 4,
                3, CharacterCard::isHunter, "HUNTER", 8);
        assertEquals(8 + 5 * 3, ec.calculateEndGamePrestige(p));
    }

    @Test
    void endingBoostSumsBaseAndConstructorPP() {
        Player p = new Player("p", Color.RED);
        p.addCharacterCard(new Constructor(
                Era.I, CardType.CHARACTER,
                CharacterType.CONSTRUCTOR, 2, 0, 3));
        p.addCharacterCard(new Constructor(
                Era.I, CardType.CHARACTER,
                CharacterType.CONSTRUCTOR, 2, 0, 4));

        EndingBoost eb = new EndingBoost(Era.II, CardType.BUILDING, BuildingName.ENDING_BOOST, 4, 5);
        assertEquals(5 + (3 + 4), eb.calculateEndGamePrestige(p));
    }

    @Test
    void ending6CharacterSumsBasePrestigeAndCompletedSets() {
        Player p = new Player("p", Color.RED);
        // One complete set of 6 → 6 PP from effect, plus basePrestige=2 from the card
        for (CharacterType t :
                CharacterType.values()) {
            switch (t) {
                case HUNTER:
                    p.addCharacterCard(new Hunter(
                            Era.I, CardType.CHARACTER, t, 2, false));
                    break;
                case ARTIST:
                    p.addCharacterCard(new Artist(
                            Era.I, CardType.CHARACTER, t, 2));
                    break;
                case CONSTRUCTOR:
                    p.addCharacterCard(new Constructor(
                            Era.I, CardType.CHARACTER, t, 2, 0, 0));
                    break;
                case INVENTOR:
                    p.addCharacterCard(new Inventor(
                            Era.I, CardType.CHARACTER, t, 2,
                            InventorIcon.BREAD));
                    break;
                case PICKER:
                    p.addCharacterCard(new Picker(
                            Era.I, CardType.CHARACTER, t, 2, 3));
                    break;
                case SHAMAN:
                    p.addCharacterCard(new Shaman(
                            Era.I, CardType.CHARACTER, t, 2, 1));
                    break;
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
}
