package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EventCardPriorityTest {

    // ── Hunt priorities ───────────────────────────────────────────────────────
    @Test
    void huntEra1HasPriority1() {
        Hunt h = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);
        assertEquals(1, h.getPriority());
    }

    @Test
    void huntEra2HasPriority2() {
        Hunt h = new Hunt(Era.II, CardType.EVENT, EventCardType.HUNT, 1);
        assertEquals(2, h.getPriority());
    }

    @Test
    void huntEra3HasPriority3() {
        Hunt h = new Hunt(Era.III, CardType.EVENT, EventCardType.HUNT, 1);
        assertEquals(3, h.getPriority());
    }

    // ── Sustentance always last ───────────────────────────────────────────────

    @Test
    void sustentanceEra1HasPriority101() {
        Sustentance s = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 2);
        assertEquals(101, s.getPriority());
    }

    @Test
    void sustentanceEra2HasPriority102() {
        Sustentance s = new Sustentance(Era.II, CardType.EVENT, EventCardType.SUSTENANCE, 2);
        assertEquals(102, s.getPriority());
    }

    @Test
    void sustentanceAlwaysAfterHuntRegardlessOfEra() {
        Hunt huntEra3   = new Hunt(Era.III, CardType.EVENT, EventCardType.HUNT, 1);
        Sustentance sustEra1 = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 2);
        assertTrue(sustEra1.getPriority() > huntEra3.getPriority());
    }

    // ── Ritual and Paintings also use era ordering ────────────────────────────

    @Test
    void ritualEra1HasPriority1() {
        Ritual r = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 3, 2);
        assertEquals(1, r.getPriority());
    }

    @Test
    void paintingsEra2HasPriority2() {
        Paintings p = new Paintings(Era.II, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        assertEquals(2, p.getPriority());
    }
}
