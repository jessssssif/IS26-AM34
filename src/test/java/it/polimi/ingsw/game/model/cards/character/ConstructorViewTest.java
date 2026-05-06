package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.shared.match.view.CardView;
import org.junit.jupiter.api.Test;

import java.util.Map;
import it.polimi.ingsw.game.model.enums.InventorIcon;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that {@link Constructor#toCardView()} exposes both
 * {@code discount} and {@code endGamePP} in extras, plus the common
 * {@code playersNumber}.
 */
class ConstructorViewTest {

    @Test
    void constructorViewExposesDiscountAndEndGamePP() {
        Constructor c = new Constructor(Era.I, CardType.CHARACTER,
                CharacterType.CONSTRUCTOR, 3, 1, 4);
        CardView view = c.toCardView();
        Map<String, String> extras = view.extras();

        assertEquals("CONSTRUCTOR", view.name());
        assertEquals("CHARACTER", view.kind());
        assertEquals("I", view.era());
        assertEquals("3", extras.get("playersNumber"));
        assertEquals("1", extras.get("discount"));
        assertEquals("4", extras.get("endGamePP"));
        assertNull(view.food());
        assertNull(view.prestige());
    }

    @Test
    void hunterViewExposesMeal() {
        Hunter h = new Hunter(Era.II, CardType.CHARACTER,
                CharacterType.HUNTER, 4, true);
        Map<String, String> extras = h.toCardView().extras();
        assertEquals("true", extras.get("meal"));
        assertEquals("4", extras.get("playersNumber"));
    }

    @Test
    void shamanViewExposesStars() {
        Shaman s = new Shaman(Era.III, CardType.CHARACTER,
                CharacterType.SHAMAN, 2, 3);
        Map<String, String> extras = s.toCardView().extras();
        assertEquals("3", extras.get("stars"));
    }

    @Test
    void inventorViewExposesIcon() {
        Inventor i = new Inventor(Era.I, CardType.CHARACTER,
                CharacterType.INVENTOR, 2,
                InventorIcon.BREAD);
        Map<String, String> extras = i.toCardView().extras();
        assertEquals("BREAD", extras.get("icon"));
    }

    @Test
    void artistViewExposesOnlyPlayersNumber() {
        // Artist has no extra payload — only the generic playersNumber
        Artist a = new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2);
        Map<String, String> extras = a.toCardView().extras();
        assertEquals("2", extras.get("playersNumber"));
        assertEquals(1, extras.size(), "Artist should expose only playersNumber, found " + extras);
    }
}
