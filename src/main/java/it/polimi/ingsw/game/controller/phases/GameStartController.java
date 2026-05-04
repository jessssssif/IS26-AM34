package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.enums.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Handles the game-start phase: color/totem assignment and random placement
 * on the turn order tile. Each player picks a color from the client; once
 * all players have chosen, all totems are placed randomly on the turn order
 * tile, defining the first round's turn order.
 */
public class GameStartController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final Runnable onGameStarted;
    private final EventHandler eventHandler;

    private static final List<Integer> STARTING_FOOD = List.of(2, 3, 3, 4, 4);
    private final Set<Color> assignedColors = new HashSet<>();

    // ── Constructors ──────────────────────────────────────────────────────

    /** Backward-compatible constructor — creates a default {@link EventHandlerImpl}. */
    public GameStartController(List<Player> players, Dashboard dashboard,
                               Runnable onGameStarted) {
        this(players, dashboard, onGameStarted, new EventHandlerImpl());
    }

    public GameStartController(List<Player> players, Dashboard dashboard,
                               Runnable onGameStarted, EventHandler eventHandler) {
        this.players      = players;
        this.dashboard    = dashboard;
        this.onGameStarted = onGameStarted;
        this.eventHandler = eventHandler;
    }

    // ── Public entry point ────────────────────────────────────────────────

    /**
     * Called when a player chooses their color.
     * Rejects already-taken colors silently.
     * Once all players have chosen, totems are randomly placed on the turn
     * order tile and starting food is distributed.
     */
    public synchronized void handleColorChoice(String nickname, Color color) {
        if (assignedColors.contains(color)) {
            eventHandler.AddEvent("event",     "ERROR");
            eventHandler.AddEvent("recipient", nickname);
            eventHandler.AddEvent("message",   "Color " + color.name() + " is already taken.");
            eventHandler.SendAllEvents();
            return;
        }

        Player player = findByNickname(nickname);
        if (player == null) return;

        player.setColor(color);
        assignedColors.add(color);

        // Notify the choosing player that their color was accepted
        eventHandler.AddEvent("event",     "COLOR_ASSIGNED");
        eventHandler.AddEvent("recipient", nickname);
        eventHandler.AddEvent("color",     color.name());
        eventHandler.SendAllEvents();

        // Broadcast to all so every client can update the color picker
        eventHandler.AddEvent("event",          "COLOR_TAKEN");
        eventHandler.AddEvent("color",          color.name());
        eventHandler.AddEvent("assignedColors", assignedColors.stream()
                .map(Color::name)
                .collect(Collectors.toList()));
        eventHandler.SendAllEvents();

        if (assignedColors.size() == players.size()) {
            placeTotemRandomly();
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────

    private void placeTotemRandomly() {
        List<Player> shuffled = new ArrayList<>(players);
        Collections.shuffle(shuffled);
        dashboard.initializeTurnOrderTile(shuffled);

        // Distribute starting food: 1st→2, 2nd&3rd→3, 4th&5th→4
        for (int i = 0; i < shuffled.size(); i++) {
            shuffled.get(i).addFood(STARTING_FOOD.get(i));
        }

        // Broadcast the final turn order with starting food to all clients
        List<Map<String, Object>> turnOrder = new ArrayList<>();
        for (int i = 0; i < shuffled.size(); i++) {
            Player p = shuffled.get(i);
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("position", i + 1);
            entry.put("nickname", p.getNickname());
            entry.put("color",    p.getColor().name());
            entry.put("food",     p.getFood());
            turnOrder.add(entry);
        }

        eventHandler.AddEvent("event",     "GAME_STARTED");
        eventHandler.AddEvent("turnOrder", turnOrder);
        eventHandler.SendAllEvents();

        // Prompt the first player to place their totem
        if (!shuffled.isEmpty()) {
            Player first = shuffled.get(0);
            broadcastOfferTilesAvailable(first.getNickname());
            broadcastRowsSnapshot(first.getNickname());
            eventHandler.AddEvent("event",     "PLACE_YOUR_TOTEM");
            eventHandler.AddEvent("recipient", first.getNickname());
            eventHandler.AddEvent("food",      first.getFood());
            eventHandler.AddEvent("prestige",  first.getPrestige());
            eventHandler.SendAllEvents();
        }

        onGameStarted.run();
    }

    /**
     * Emits a {@code PICKABLE_UPDATED} event with the full upper/lower
     * row contents so the placing player can decide which tile to
     * take based on what's available — at placement time the proper
     * "pickable" notion does not yet apply (no tile chosen yet), but
     * the rows themselves are public information on the physical
     * board, so the client gets to render them.
     */
    private void broadcastRowsSnapshot(String recipientNickname) {
        if (dashboard == null) return;
        java.util.List<it.polimi.ingsw.shared.match.view.CardView> upper = new java.util.ArrayList<>();
        java.util.List<it.polimi.ingsw.shared.match.view.CardView> lower = new java.util.ArrayList<>();
        for (it.polimi.ingsw.game.model.cards.Card c : dashboard.getUpperRow()) {
            upper.add(it.polimi.ingsw.shared.match.view.CardViewBuilder.fromCard(c));
        }
        for (it.polimi.ingsw.game.model.cards.Card c : dashboard.getLowerRow()) {
            lower.add(it.polimi.ingsw.shared.match.view.CardViewBuilder.fromCard(c));
        }
        eventHandler.AddEvent("event",     "PICKABLE_UPDATED");
        eventHandler.AddEvent("recipient", recipientNickname);
        eventHandler.AddEvent("upper",     upper);
        eventHandler.AddEvent("lower",     lower);
        eventHandler.SendAllEvents();
    }

    /**
     * Builds and broadcasts the {@code OFFER_TILES_AVAILABLE} event,
     * carrying a snapshot of every offer tile (free or occupied) so the
     * recipient client can render its placement options. Sent right
     * before {@code PLACE_YOUR_TOTEM}.
     */
    private void broadcastOfferTilesAvailable(String recipientNickname) {
        java.util.List<it.polimi.ingsw.shared.match.view.OfferTileView> tiles =
                new java.util.ArrayList<>();
        // Defensive: in unit tests Dashboard may be a mock without a
        // wired OfferTrace. Skip the snapshot in that case — the
        // broadcast becomes empty but does not NPE.
        it.polimi.ingsw.game.model.dashboard.OfferTrace trace =
                dashboard == null ? null : dashboard.getOfferTrace();
        if (trace != null) {
            for (it.polimi.ingsw.game.model.dashboard.OfferCard oc : trace.getOfferCards()) {
                String label = letterLabelFor(oc.getLetterOrder());
                String occupiedColor = oc.getColor() == null ? null : oc.getColor().name();
                boolean free = oc.getColor() == null;
                tiles.add(new it.polimi.ingsw.shared.match.view.OfferTileView(
                        oc.getLetterOrder(), label, free, occupiedColor,
                        oc.getPicksFromUpper(), oc.getPicksFromLower(), oc.getFood()));
            }
        }
        eventHandler.AddEvent("event",     "OFFER_TILES_AVAILABLE");
        eventHandler.AddEvent("recipient", recipientNickname);
        eventHandler.AddEvent("tiles",     tiles);
        eventHandler.SendAllEvents();
    }

    private static String letterLabelFor(int letterOrder) {
        // 0 → A, 1 → B, ... — must match the OFFER_TILE_DEFS order in
        // DashboardFactory. Any value out of A..Z falls back to the
        // numeric form.
        if (letterOrder >= 0 && letterOrder <= 25) {
            return String.valueOf((char) ('A' + letterOrder));
        }
        return String.valueOf(letterOrder);
    }

    private Player findByNickname(String nickname) {
        return players.stream()
                .filter(p -> p.getNickname().equals(nickname))
                .findFirst()
                .orElse(null);
    }
}