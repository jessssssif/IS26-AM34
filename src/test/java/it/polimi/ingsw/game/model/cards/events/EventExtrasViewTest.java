package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import it.polimi.ingsw.shared.match.view.CardView;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that every {@code EventCard} subclass exposes its per-Era
 * payload in {@link CardView#extras()}: Sustentance.pointLostPerCharacter,
 * Hunt.prestige, Ritual gain/lose, Paintings thresholds and PP.
 *
 * <p>Top-level {@code food} and {@code prestige} are always {@code null}
 * for events: their numbers are per-condition (loss per unfed character,
 * PP per Hunter, …), not single canonical values.
 */
class EventExtrasViewTest {

    @Test
    void sustentanceExposesPrestigeLostPerCharacter() {
        Sustentance s = new Sustentance(Era.II, CardType.EVENT,
                EventCardType.SUSTENANCE, 3);
        Map<String, String> extras = s.toCardView().extras();

        assertEquals("EVENT", s.toCardView().kind());
        assertEquals("SUSTENANCE", s.toCardView().name());
        assertEquals("II", s.toCardView().era());
        assertEquals("3", extras.get("prestigeLostPerCharacter"));
    }

    @Test
    void huntExposesPrestigePerHunter() {
        Hunt h = new Hunt(Era.III, CardType.EVENT, EventCardType.HUNT, 3);
        Map<String, String> extras = h.toCardView().extras();
        assertEquals("3", extras.get("prestigePerHunter"));
    }

    @Test
    void ritualExposesMajorityAndMinorityPP() {
        Ritual r = new Ritual(Era.II, CardType.EVENT, EventCardType.RITUAL, 7, 3);
        Map<String, String> extras = r.toCardView().extras();
        assertEquals("7", extras.get("prestigeMajority"));
        assertEquals("3", extras.get("prestigeMinority"));
    }

    @Test
    void paintingsExposesThresholdsAndPP() {
        Paintings p = new Paintings(Era.III, CardType.EVENT, EventCardType.PAINTINGS, 1, 4, 3);
        Map<String, String> extras = p.toCardView().extras();
        assertEquals("1", extras.get("maxArtists"));
        assertEquals("4", extras.get("prestigeLoss"));
        assertEquals("3", extras.get("prestigePerArtist"));
    }

    @Test
    void eventViewsHaveNoTopLevelFoodOrPrestige() {
        CardView sv = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 1).toCardView();
        CardView hv = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1).toCardView();
        CardView rv = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 4, 2).toCardView();
        CardView pv = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2).toCardView();
        for (CardView v : new CardView[] { sv, hv, rv, pv }) {
            assertNull(v.food(), v.name() + " must not expose top-level food");
            assertNull(v.prestige(), v.name() + " must not expose top-level prestige");
        }
    }
}
