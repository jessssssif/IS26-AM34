package it.polimi.ingsw.game.model.cards.events;


import it.polimi.ingsw.shared.match.view.CardViewBuilder;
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
        Map<String, String> extras = CardViewBuilder.fromCard(s).extras();

        assertEquals("EVENT", CardViewBuilder.fromCard(s).kind());
        assertEquals("SUSTENANCE", CardViewBuilder.fromCard(s).name());
        assertEquals("II", CardViewBuilder.fromCard(s).era());
        assertEquals("3", extras.get("prestigeLostPerCharacter"));
    }

    @Test
    void huntExposesPrestigePerHunter() {
        Hunt h = new Hunt(Era.III, CardType.EVENT, EventCardType.HUNT, 3);
        Map<String, String> extras = CardViewBuilder.fromCard(h).extras();
        assertEquals("3", extras.get("prestigePerHunter"));
    }

    @Test
    void ritualExposesMajorityAndMinorityPP() {
        Ritual r = new Ritual(Era.II, CardType.EVENT, EventCardType.RITUAL, 7, 3);
        Map<String, String> extras = CardViewBuilder.fromCard(r).extras();
        assertEquals("7", extras.get("prestigeMajority"));
        assertEquals("3", extras.get("prestigeMinority"));
    }

    @Test
    void paintingsExposesThresholdsAndPP() {
        Paintings p = new Paintings(Era.III, CardType.EVENT, EventCardType.PAINTINGS, 1, 4, 3);
        Map<String, String> extras = CardViewBuilder.fromCard(p).extras();
        assertEquals("1", extras.get("penaltyThreshold"));
        assertEquals("4", extras.get("prestigeLoss"));
        assertEquals("3", extras.get("prestigePerArtist"));
    }

    @Test
    void eventViewsHaveNoTopLevelFoodOrPrestige() {
        CardView sv = CardViewBuilder.fromCard(new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 1));
        CardView hv = CardViewBuilder.fromCard(new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1));
        CardView rv = CardViewBuilder.fromCard(new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 4, 2));
        CardView pv = CardViewBuilder.fromCard(new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2));
        for (CardView v : new CardView[] { sv, hv, rv, pv }) {
            assertNull(v.food(), v.name() + " must not expose top-level food");
            assertNull(v.prestige(), v.name() + " must not expose top-level prestige");
        }
    }
}
