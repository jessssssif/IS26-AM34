package it.polimi.ingsw;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.EventCardType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Drives a 2-player game via the public {@link GameStateController} API
 * mimicking the manual CLI playback the user performed (LEFTMOST tile,
 * FIRST pickable card). After every action it dumps the full server-side
 * snapshot — both players' resources and decks, both rows of the offer
 * board, and the offer track tile occupancy — so the test log reads like
 * a multi-pane CLI without any client-side {@code show} command needed.
 *
 * <p>Per-round invariant under test: at the moment the last picker of a
 * round starts their action, if the lower row contains any
 * {@link EventCard}, the round-end resolution must broadcast a matching
 * {@code *_RESOLVED} event for every distinct event type present (so a
 * lower row with {@code PAINTINGS} + {@code RITUAL} demands both
 * {@code PAINTINGS_RESOLVED} and {@code RITUAL_RESOLVED}). When the lower
 * row holds no events the test logs the no-op explicitly and lets the
 * round pass — silence is acceptable only when there is nothing to
 * resolve.
 *
 * <p>The simulation continues until {@code GAME_ENDED} fires (or a 25-
 * round watchdog trips, which would itself fail the test).
 */
class LowerRowEventResolutionTest {

    private static final Color[] COLORS = {Color.BLUE, Color.RED, Color.BLACK, Color.WHITE, Color.YELLOW};
    private static final int ROUND_GUARD = 25;

    // ── Recorder: append-only event journal ─────────────────────────────

    /**
     * Append-only event journal. Each {@link #sendAllEvents()} flush is
     * frozen as one map snapshot; {@link #consumeFirst(String)} pops the
     * earliest occurrence (used to drive prompt-driven phases like
     * {@code PLACE_YOUR_TOTEM} or {@code YOUR_TURN}); {@link #has} and
     * {@link #count} read non-destructively.
     */
    private static final class Recorder implements EventHandler {
        final List<Map<String, Object>> log = new ArrayList<>();
        private final Map<String, Object> buf = new LinkedHashMap<>();

        @Override public void addEvent(String key, Object value) { buf.put(key, value); }

        @Override public void sendAllEvents() {
            if (buf.isEmpty()) return;
            log.add(new LinkedHashMap<>(buf));
            buf.clear();
        }

        boolean has(String event) {
            return log.stream().anyMatch(e -> event.equals(e.get("event")));
        }

        int count(String event) {
            return (int) log.stream().filter(e -> event.equals(e.get("event"))).count();
        }

        Map<String, Object> consumeFirst(String event) {
            for (int i = 0; i < log.size(); i++) {
                if (event.equals(log.get(i).get("event"))) return log.remove(i);
            }
            return null;
        }
    }

    // ── The test ────────────────────────────────────────────────────────

    @Test
    @DisplayName("Manual-style 2-player playback: events in lower row at end of picks must be resolved")
    void manualPlaybackResolvesLowerRowEvents() {
        int playerCount = 2;

        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        List<Player> players = setup.players;

        Recorder rec = new Recorder();
        GameStateController ctrl = new GameStateController(players, dashboard, rec);

        // Color choice — fixed to mimic the user's CLI session (alice→RED, mario→BLUE).
        // The first player in `players` is the room host; we can't assume
        // nicknames match the user's session, so we just walk the list.
        log("=== COLOR CHOICE PHASE ===");
        for (int i = 0; i < playerCount; i++) {
            Player p = players.get(i);
            ctrl.handleColorChoice(p.getNickname(), COLORS[i]);
            dumpSnapshot(players, dashboard, p.getNickname() + " chose " + COLORS[i]);
        }

        int roundsWithEvents = 0;
        int roundsWithoutEvents = 0;
        int round;

        for (round = 1; round <= ROUND_GUARD && !rec.has("GAME_ENDED"); round++) {
            log("");
            log("════════════════════ ROUND " + round + " ════════════════════");

            // Phase 1: totem placement, in turn-order.
            log("--- placement phase ---");
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> prompt = rec.consumeFirst("PLACE_YOUR_TOTEM");
                if (prompt == null) break;
                String nick = (String) prompt.get("recipient");

                OfferCard tile = leftmostFreeTile(dashboard);
                if (tile == null) fail("Round " + round + ": no free tile for " + nick);
                ctrl.handleTotemPlacement(nick, tile);
                dumpSnapshot(players, dashboard,
                        nick + " placed totem on tile letterOrder=" + tile.getLetterOrder());
            }

            // Phase 2: action turns. Snapshot the lower row at the start of
            // each player's turn — the snapshot at the start of the LAST
            // player's turn is what determines whether end-of-round event
            // resolution must fire (the dashboard isn't refreshed between
            // picks, so it doesn't matter much, but we want the tightest
            // possible "before" state).
            log("--- action phase ---");
            int eventsBeforeRoundEnd = rec.count("ROUND_EVENTS_RESOLVING");
            List<Card> lowerRowAtLastPickStart = null;

            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> turn = rec.consumeFirst("YOUR_TURN");
                if (turn == null) break;
                String nick = (String) turn.get("recipient");
                Player p = findPlayer(players, nick);

                if (i == playerCount - 1) {
                    lowerRowAtLastPickStart = new ArrayList<>(dashboard.getLowerRow());
                }

                OfferCard slot = dashboard.getOfferCardForPlayer(p);
                if (slot == null) {
                    log("  WARN: " + nick + " has no slot, skipping action");
                    continue;
                }

                pickN(ctrl, dashboard, p, nick, true, slot.getPicksFromUpper());
                pickN(ctrl, dashboard, p, nick, false, slot.getPicksFromLower());

                // If the totem hasn't auto-returned (e.g. picks remained
                // optional), end the turn explicitly.
                if (dashboard.getOfferCardForPlayer(p) != null) {
                    ctrl.handleTurnEnd(nick);
                }
                dumpSnapshot(players, dashboard, nick + " completed action");
            }

            // Phase 3: drain any extra-turn prompts (e.g. a Picker grants
            // an additional pick from the upper row).
            log("--- extra turns ---");
            int extraGuard = 0;
            while (extraGuard++ < playerCount * 8) {
                Map<String, Object> extra = rec.consumeFirst("EXTRA_TURN_ACTION");
                if (extra == null) break;
                String nick = (String) extra.get("recipient");
                Player p = findPlayer(players, nick);
                Card pickable = dashboard.getUpperRowTotal().stream()
                        .filter(c -> c.isPickable(p))
                        .findFirst().orElse(null);
                if (pickable != null) {
                    ctrl.handleExtraCardPick(nick, pickable);
                    dumpSnapshot(players, dashboard, nick + " extra-picked " + pickable);
                } else {
                    ctrl.handleExtraTurnSkip(nick);
                    dumpSnapshot(players, dashboard, nick + " skipped extra turn");
                }
            }
            // Drain skip prompts too — same shape, separate event type.
            while (extraGuard++ < playerCount * 16) {
                Map<String, Object> skip = rec.consumeFirst("EXTRA_TURN_SKIPPED");
                if (skip == null) break;
            }

            // ── Per-round invariant ───────────────────────────────────
            log("--- end-of-round invariant check ---");
            if (lowerRowAtLastPickStart == null) {
                log("Round " + round + ": no actions took place (game likely already ended)");
            } else {
                List<EventCard> eventsAtPickStart = lowerRowAtLastPickStart.stream()
                        .filter(Card::isEventCard)
                        .map(c -> (EventCard) c)
                        .toList();

                if (eventsAtPickStart.isEmpty()) {
                    log("Round " + round + ": lower row had 0 events at start of last pick — "
                            + "no resolution expected ✓");
                    roundsWithoutEvents++;
                } else {
                    log("Round " + round + ": lower row held " + eventsAtPickStart.size()
                            + " event(s) at start of last pick: "
                            + eventsAtPickStart.stream().map(Object::toString)
                            .collect(Collectors.joining(", ")));

                    int roundEventsAfter = rec.count("ROUND_EVENTS_RESOLVING");
                    assertTrue(roundEventsAfter > eventsBeforeRoundEnd,
                            "Round " + round + ": ROUND_EVENTS_RESOLVING did not fire despite "
                                    + eventsAtPickStart.size() + " event(s) in lower row");

                    final int roundForLambda = round;
                    // Distinct event types in the lower row → each demands
                    // a matching *_RESOLVED broadcast.
                    eventsAtPickStart.stream()
                            .map(EventCard::getEventCardType)
                            .distinct()
                            .forEach(type -> {
                                String resolvedEvent = resolvedEventName(type);
                                assertTrue(rec.has(resolvedEvent),
                                        "Round " + roundForLambda + ": " + type + " was in lower row but "
                                                + resolvedEvent + " never fired");
                                log("  " + type + " → " + resolvedEvent + " ✓");
                            });
                    roundsWithEvents++;
                }
            }

            // Simulate each connected player's ack so the server advances.
            for (Player p : players) {
                ctrl.handleNextRoundAck(p.getNickname());
            }
        }

        log("");
        log("════════════════════ TEST SUMMARY ════════════════════");
        log("Rounds played:           " + (round - 1));
        log("Rounds with events:      " + roundsWithEvents);
        log("Rounds without events:   " + roundsWithoutEvents);
        log("GAME_ENDED reached:      " + rec.has("GAME_ENDED"));
        log("ROUND_EVENTS_RESOLVING:  " + rec.count("ROUND_EVENTS_RESOLVING"));
        log("PAINTINGS_RESOLVED:      " + rec.count("PAINTINGS_RESOLVED"));
        log("RITUAL_RESOLVED:         " + rec.count("RITUAL_RESOLVED"));
        log("HUNT_RESOLVED:           " + rec.count("HUNT_RESOLVED"));
        log("SUSTENTANCE_RESOLVED:    " + rec.count("SUSTENTANCE_RESOLVED"));

        assertTrue(rec.has("GAME_ENDED"),
                "Game did not reach GAME_ENDED within " + ROUND_GUARD + " rounds");
        assertEquals(rec.count("ROUND_EVENTS_RESOLVING"), roundsWithEvents + roundsWithoutEvents,
                "ROUND_EVENTS_RESOLVING should fire exactly once per completed round");
    }

    // ── Helpers ────────────────────────────────────────────────────────

    private static String resolvedEventName(EventCardType type) {
        return switch (type) {
            case PAINTINGS  -> "PAINTINGS_RESOLVED";
            case RITUAL     -> "RITUAL_RESOLVED";
            case HUNT       -> "HUNT_RESOLVED";
            case SUSTENANCE -> "SUSTENTANCE_RESOLVED";
        };
    }

    private static OfferCard leftmostFreeTile(Dashboard d) {
        return d.getOfferTrace().getOfferCards().stream()
                .filter(d::isOfferCardFree)
                .min(Comparator.comparingInt(OfferCard::getLetterOrder))
                .orElse(null);
    }

    private static void pickN(GameStateController ctrl, Dashboard d, Player p,
                              String nick, boolean fromUpper, int picks) {
        for (int i = 0; i < picks; i++) {
            List<Card> row = fromUpper ? d.getUpperRowTotal() : d.getLowerRow();
            Card next = row.stream().filter(c -> c.isPickable(p)).findFirst().orElse(null);
            if (next == null) return;
            ctrl.handleCardPick(nick, next, fromUpper);
        }
    }

    private static Player findPlayer(List<Player> players, String nick) {
        return players.stream()
                .filter(p -> p.getNickname().equals(nick))
                .findFirst()
                .orElseThrow();
    }

    /**
     * Dumps the full server-side snapshot — equivalent to typing every
     * possible {@code show} command in sequence on the CLI. Verbose by
     * design: this is the test's primary diagnostic when it fails.
     */
    private static void dumpSnapshot(List<Player> players, Dashboard d, String label) {
        log("  ┌── " + label);
        for (Player p : players) {
            String chars = p.getCharacterDeque().stream()
                    .map(CharacterCard::toString)
                    .collect(Collectors.joining(", "));
            String builds = p.getBuildingDeque().stream()
                    .map(BuildingCard::toString)
                    .collect(Collectors.joining(", "));
            log("  │  " + p.getNickname() + " [" + p.getColor() + "]"
                    + "  food=" + p.getFood()
                    + "  PP=" + p.getPrestige()
                    + (chars.isEmpty()  ? "" : "  chars=[" + chars + "]")
                    + (builds.isEmpty() ? "" : "  builds=[" + builds + "]"));
        }
        log("  │  upper: " + formatRow(d.getUpperRowTotal()));
        log("  │  lower: " + formatRow(d.getLowerRow()));
        log("  │  offer track:");
        for (OfferCard t : d.getOfferTrace().getOfferCards()) {
            String status = d.isOfferCardFree(t)
                    ? "FREE"
                    : "occupied=" + t.getColor();
            log("  │    [letter=" + t.getLetterOrder() + "]"
                    + "  " + status
                    + "  pick(upper=" + t.getPicksFromUpper()
                    + ", lower=" + t.getPicksFromLower() + ")"
                    + "  food=" + t.getFood());
        }
        log("  └──");
    }

    private static String formatRow(List<Card> row) {
        if (row.isEmpty()) return "(empty)";
        return row.stream()
                .map(c -> c.toString() + (c.isEventCard() ? "[EVENT]" : ""))
                .collect(Collectors.joining(", "));
    }

    private static void log(String msg) {
        System.out.println(msg);
    }
}
