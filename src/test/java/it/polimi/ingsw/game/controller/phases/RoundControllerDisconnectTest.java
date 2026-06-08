package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.game.model.dashboard.PositionCard;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for the disconnect/reconnect flow inside
 * {@link RoundController}. They cover the three behaviours required
 * by the spec: skip of subsequent turns of an offline player,
 * auto-placement on the first free offer tile (letter order) and the
 * rejoin of an offline totem to the turn order tile at round end.
 */
class RoundControllerDisconnectTest {

    private Player a;
    private Player b;
    private OfferCard tileA;
    private OfferCard tileB;
    private OfferCard tileC;
    private Recorder rec;

    @BeforeEach
    void setUp() {
        a = new Player("a", Color.RED);
        b = new Player("b", Color.BLUE);
        a.setColor(Color.RED);
        b.setColor(Color.BLUE);
        tileA = new OfferCard(null, 0, 0, 0, 1); // letterOrder 0 → first
        tileB = new OfferCard(null, 0, 1, 1, 0);
        tileC = new OfferCard(null, 0, 2, 0, 1);
        rec = new Recorder();
    }

    private Dashboard dashboardWith(Card upper, Card lower) {
        List<Card> u = new ArrayList<>();
        List<Card> l = new ArrayList<>();
        if (upper != null) u.add(upper);
        if (lower != null) l.add(lower);
        Dashboard d = new Dashboard(
                u, l,
                new OfferTrace(List.of(tileA, tileB, tileC)),
                new ArrayList<>(List.of(new PositionCard(3, 0, null), new PositionCard(0, -2, null))),
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
        d.initializeTurnOrderTile(List.of(a, b));
        return d;
    }

    private static Card hunter() {
        return new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
    }

    @Test
    void offlinePlacementSlotIsAutoPlacedOnFirstFreeTile() {
        Dashboard d = dashboardWith(hunter(), hunter());
        RoundController round = new RoundController(List.of(a, b), d, () -> {}, rec);

        a.setOnline(false);
        round.handleTotemPlacement("b", tileB); // b plays first, then a is auto-placed
        round.onPlayerDisconnected("a"); // safety hook (no-op since a is not current)

        // a must end up on the first FREE tile in letter order, which is tile A
        // (tileB was just occupied by b). letterOrder: A=0, B=1, C=2.
        assertEquals(a.getColor(), tileA.getColor(),
                "Offline player a must be auto-placed on the first free offer tile (A).");
        assertTrue(rec.has("TURN_SKIPPED"), "TURN_SKIPPED event must be emitted for a.");
        Map<String, Object> skip = rec.consumeFirst("TURN_SKIPPED");
        assertNotNull(skip);
        assertEquals("a", skip.get("nickname"));
        assertEquals("disconnected", skip.get("reason"));
    }

    @Test
    void offlinePlayerSlotIsSkippedDuringActionPhase() {
        Dashboard d = dashboardWith(hunter(), hunter());
        RoundController round = new RoundController(List.of(a, b), d, () -> {}, rec);

        round.handleTotemPlacement("a", tileB); // a → B (1 lower pick)
        round.handleTotemPlacement("b", tileC); // b → C (1 upper pick)
        // Action phase starts: a is first in offer order (tileB precedes tileC).

        a.setOnline(false);
        round.onPlayerDisconnected("a");
        // a's current action turn must be auto-ended, and b must be prompted.

        assertTrue(rec.has("TURN_SKIPPED"),
                "Skipping a's action turn must emit TURN_SKIPPED.");
    }

    @Test
    void offlineRejoinsNextRound() {
        // Empty rows so action turns auto-end and the round closes via
        // advanceAction's terminal branch — the path that used to forget
        // the offline totem on the offer track.
        Dashboard d = dashboardWith(null, null);
        a.setOnline(false);
        RoundController round = new RoundController(List.of(a, b), d, () -> {}, rec);

        // Round 1 on the real dashboard: a is auto-placed, b plays and ends.
        round.startPlacementRound();
        round.handleTotemPlacement("b", tileB);

        assertTrue(d.getPlayersInTurnOrder(List.of(a, b)).contains(a),
                "Offline player must rejoin the turn order tile at round end.");

        // Round 2 on the SAME dashboard: a reconnects and must be prompted.
        a.setOnline(true);
        rec.clearLog();
        round.startPlacementRound();
        round.handleTotemPlacement("b", tileA);

        rec.consumeFirst("PLACE_YOUR_TOTEM");
        Map<String, Object> prompt = rec.consumeFirst("PLACE_YOUR_TOTEM");
        assertNotNull(prompt, "Reconnected player must be prompted in round 2.");
        assertEquals("a", prompt.get("recipient"));
    }

    /** Minimal {@link EventHandler} test recorder. */
    private static final class Recorder implements EventHandler {
        private final List<Map<String, Object>> log = new ArrayList<>();
        private final Map<String, Object> buf = new LinkedHashMap<>();

        public void clearLog() { log.clear(); }

        @Override public void addEvent(String key, Object value) { buf.put(key, value); }

        @Override public void sendAllEvents() {
            if (buf.isEmpty()) return;
            log.add(new LinkedHashMap<>(buf));
            buf.clear();
        }

        @SuppressWarnings("SameParameterValue")
        boolean has(String event) {
            for (Map<String, Object> e : log) if (event.equals(e.get("event"))) return true;
            return false;
        }

        @SuppressWarnings("SameParameterValue")
        Map<String, Object> consumeFirst(String event) {
            for (int i = 0; i < log.size(); i++) {
                if (event.equals(log.get(i).get("event"))) return log.remove(i);
            }
            return null;
        }
    }
}