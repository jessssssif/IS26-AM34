package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EventCardPriorityTest {

    // ── Hunt priorities ───────────────────────────────────────────────────────

    @Test
    void huntEra1HasPriority1() {
        Hunt h = new Hunt(CardType.EVENT, Era.I, EventCardType.HUNT, 1);
        assertEquals(1, h.getPriority());
    }

    @Test
    void huntEra2HasPriority2() {
        Hunt h = new Hunt(CardType.EVENT, Era.II, EventCardType.HUNT, 1);
        assertEquals(2, h.getPriority());
    }

    @Test
    void huntEra3HasPriority3() {
        Hunt h = new Hunt(CardType.EVENT, Era.III, EventCardType.HUNT, 1);
        assertEquals(3, h.getPriority());
    }

    // ── Sustentance always last ───────────────────────────────────────────────

    @Test
    void sustentanceEra1HasPriority101() {
        Sustentance s = new Sustentance(CardType.EVENT, Era.I, EventCardType.SUSTENANCE, 2);
        assertEquals(101, s.getPriority());
    }

    @Test
    void sustentanceEra2HasPriority102() {
        Sustentance s = new Sustentance(CardType.EVENT, Era.II, EventCardType.SUSTENANCE, 2);
        assertEquals(102, s.getPriority());
    }

    @Test
    void sustentanceAlwaysAfterHuntRegardlessOfEra() {
        Hunt huntEra3   = new Hunt(CardType.EVENT, Era.III, EventCardType.HUNT, 1);
        Sustentance sustEra1 = new Sustentance(CardType.EVENT, Era.I, EventCardType.SUSTENANCE, 2);
        assertTrue(sustEra1.getPriority() > huntEra3.getPriority());
    }

    // ── Ritual and Paintings also use era ordering ────────────────────────────

    @Test
    void ritualEra1HasPriority1() {
        Ritual r = new Ritual(CardType.EVENT, Era.I, EventCardType.RITUAL, 3, 2);
        assertEquals(1, r.getPriority());
    }

    @Test
    void paintingsEra2HasPriority2() {
        Paintings p = new Paintings(CardType.EVENT, Era.II, EventCardType.PAINTINGS, 1, 3, 2);
        assertEquals(2, p.getPriority());
    }
}
