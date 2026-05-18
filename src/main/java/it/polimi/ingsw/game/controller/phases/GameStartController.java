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
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.CardViewBuilder;
import it.polimi.ingsw.shared.match.view.OfferTileView;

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

    /** Convenience constructor that wires a default {@link EventHandlerImpl}. */
    public GameStartController(List<Player> players, Dashboard dashboard,
                               Runnable onGameStarted) {
        this(players, dashboard, onGameStarted, new EventHandlerImpl());
    }

    public GameStartController(List<Player> players, Dashboard dashboard,
                               Runnable onGameStarted, EventHandler eventHandler) {
        this.players = players;
        this.dashboard = dashboard;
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
            eventHandler.addEvent("event", "ERROR");
            eventHandler.addEvent("recipient", nickname);
            eventHandler.addEvent("message", "Color " + color.name() + " is already taken.");
            eventHandler.sendAllEvents();
            return;
        }

        Player player = findByNickname(nickname);
        if (player == null) return;

        player.setColor(color);
        assignedColors.add(color);

        // Notify the choosing player that their color was accepted
        eventHandler.addEvent("event", "COLOR_ASSIGNED");
        eventHandler.addEvent("recipient", nickname);
        eventHandler.addEvent("color", color.name());
        eventHandler.sendAllEvents();

        // Broadcast to all so every client can update the color picker
        eventHandler.addEvent("event", "COLOR_TAKEN");
        eventHandler.addEvent("color", color.name());
        eventHandler.addEvent("assignedColors", assignedColors.stream()
                .map(Color::name)
                .collect(Collectors.toList()));
        eventHandler.sendAllEvents();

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
            entry.put("color", p.getColor().name());
            entry.put("food", p.getFood());
            turnOrder.add(entry);
        }

        // Send OFFER_TILES_AVAILABLE + BOARD_ROWS_UPDATED before
        // GAME_STARTED so that when the GuiClientView reacts to the
        // state change (WAITING → switch to GAME scene) the model
        // already has the offer tiles + board cards populated. Race
        // condition fix: non-actor clients used to see an empty offer
        // track at first because the GAME_STARTED event triggered the
        // scene swap before OFFER_TILES_AVAILABLE had updated the model.
        if (!shuffled.isEmpty()) {
            Player first = shuffled.get(0);
            broadcastOfferTilesAvailable(first.getNickname());
            broadcastRowsSnapshot();
        }

        eventHandler.addEvent("event", "GAME_STARTED");
        eventHandler.addEvent("turnOrder", turnOrder);
        eventHandler.sendAllEvents();

        // Prompt the first player to place their totem
        if (!shuffled.isEmpty()) {
            Player first = shuffled.get(0);
            eventHandler.addEvent("event", "PLACE_YOUR_TOTEM");
            eventHandler.addEvent("recipient", first.getNickname());
            eventHandler.addEvent("scope", "ROOM");
            eventHandler.addEvent("food", first.getFood());
            eventHandler.addEvent("prestige", first.getPrestige());
            eventHandler.sendAllEvents();
        }

        onGameStarted.run();
    }

    /**
     * Emits a {@code BOARD_ROWS_UPDATED} event with the full visible
     * row contents — broadcast to the whole room so every player can
     * render the board with all cards visible.
     */
    private void broadcastRowsSnapshot() {
        if (dashboard == null) return;
        List<CardView> upper = new ArrayList<>();
        List<CardView> lower = new ArrayList<>();
        for (Card c : dashboard.getUpperRowTotal()) {
            upper.add(CardViewBuilder.fromCard(c));
        }
        for (Card c : dashboard.getLowerRowTotal()) {
            lower.add(CardViewBuilder.fromCard(c));
        }
        eventHandler.addEvent("event", "BOARD_ROWS_UPDATED");
        eventHandler.addEvent("upper", upper);
        eventHandler.addEvent("lower", lower);
        eventHandler.sendAllEvents();
    }

    /**
     * Builds and broadcasts the {@code OFFER_TILES_AVAILABLE} event,
     * carrying a snapshot of every offer tile (free or occupied) so the
     * recipient client can render its placement options. Sent right
     * before {@code PLACE_YOUR_TOTEM}.
     */
    private void broadcastOfferTilesAvailable(String recipientNickname) {
        List<OfferTileView> tiles =
                new ArrayList<>();
        // Defensive: in unit tests Dashboard may be a mock without a
        // wired OfferTrace. Skip the snapshot in that case — the
        // broadcast becomes empty but does not NPE.
        OfferTrace trace =
                dashboard == null ? null : dashboard.getOfferTrace();
        if (trace != null) {
            for (OfferCard oc : trace.getOfferCards()) {
                String label = letterLabelFor(oc.getLetterOrder());
                String occupiedColor = oc.getColor() == null ? null : oc.getColor().name();
                boolean free = oc.getColor() == null;
                tiles.add(new OfferTileView(
                        oc.getLetterOrder(), label, free, occupiedColor,
                        oc.getPicksFromUpper(), oc.getPicksFromLower(), oc.getFood()));
            }
        }
        eventHandler.addEvent("event", "OFFER_TILES_AVAILABLE");
        eventHandler.addEvent("recipient", recipientNickname);
        eventHandler.addEvent("scope", "ROOM");
        eventHandler.addEvent("tiles", tiles);
        eventHandler.sendAllEvents();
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
