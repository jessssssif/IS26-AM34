package it.polimi.ingsw.client.match;

import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * Client-side in-game state container. Observable.
 *
 * <p>Every mutator notifies registered {@link ModelListener}s after
 * changing state. The notification is parameterless — listeners are
 * expected to read whatever they need from the model on each call.
 *
 * <p>{@code CopyOnWriteArrayList} for listeners: writes (add/remove)
 * are rare, reads (notify) are frequent and run during mutation;
 * the iteration must not throw if a listener removes itself in
 * response to {@code onChanged}.
 *
 * <p>Holds a per-nickname {@link PlayerState} map fed by the
 * incremental {@code FOOD_CHANGED}/{@code PRESTIGE_CHANGED}/...
 * events the server broadcasts to the whole room.
 */
public class ClientMatchModel {

    public enum InteractionState {
        WAITING,
        CHOOSING_COLOR,
        PLACE_TOTEM,
        TURN_ACTION,
        EXTRA_TURN_ACTION,
        GAME_ENDED,
        SUSPENDED
    }

    private String nickname;
    private int food;
    private int prestige;
    /**
     * Cards the local player is allowed to pick on their next move.
     * Filtered server-side: events are excluded, buildings the player
     * cannot afford are excluded. Use this to validate a pick command.
     */
    private List<CardView> upperPickable = List.of();
    private List<CardView> lowerPickable = List.of();
    /**
     * Full visible row content — every card on the physical board,
     * including events (which are never pickable) and buildings the
     * player can't afford. Use this to render the board.
     */
    private List<CardView> upperDisplay = List.of();
    private List<CardView> lowerDisplay = List.of();
    private List<TurnOrderEntryView> turnOrder = List.of();
    private List<EndGameScoreView> finalScores = List.of();
    private List<LeaderboardEntryView> leaderboard = List.of();
    private List<OfferTileView> availableOfferTiles = List.of();
    private int leaderboardPlayerCount = 0;
    /**
     * Local player's rank in the most recent leaderboard broadcast,
     * or {@code 0} if the broadcast didn't carry a position for this
     * client (spectator, or pre-position protocol). Read by the CLI
     * to render the "Your position: #N" line above the table.
     */
    private int myLeaderboardPosition = 0;
    private InteractionState interactionState = InteractionState.WAITING;
    private String assignedColor;
    /**
     * Nickname of the player currently expected to act, as told by the
     * latest {@code PLACE_YOUR_TOTEM} / {@code YOUR_TURN} /
     * {@code EXTRA_TURN_ACTION} notification (which carry the recipient).
     * Surfaced in the CLI as "Waiting for: X's turn" while we are in
     * {@link InteractionState#WAITING}, so the player isn't left wondering
     * who the round is blocked on. {@code null} before any prompt has
     * been issued (lobby/setup phase) and after the game ends.
     */
    private String currentActor;
    private final Set<String> disconnectedPlayers = new HashSet<>();

    private final Map<String, PlayerState> playerStates = new LinkedHashMap<>();
    private final List<ModelListener> listeners = new CopyOnWriteArrayList<>();

    public ClientMatchModel(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            throw new IllegalArgumentException("nickname cannot be blank");
        }
        this.nickname = nickname;
    }

    // ── Observer registration ──────────────────────────────────────────────

    public void addListener(ModelListener listener) {
        if (listener != null) listeners.add(listener);
    }

    /**
     * Detaches a registered listener so it no longer receives change
     * notifications. Currently unused by the CLI (one view registered
     * for the whole session), exposed as part of the Observer
     * contract — a JavaFX view dismounting a screen will need it.
     */
    @SuppressWarnings("unused")
    public void removeListener(ModelListener listener) {
        listeners.remove(listener);
    }

    /**
     * Fires {@code onChanged} on every registered listener. Synchronous
     * — the call returns only after every listener has run.
     */
    private void fireChanged() {
        for (ModelListener l : listeners) {
            l.onChanged();
        }
    }

    // ── Read API ───────────────────────────────────────────────────────────

    public String getNickname() { return nickname; }
    public int getFood() { return food; }
    public int getPrestige() { return prestige; }
    public List<CardView> getUpperPickable() { return new ArrayList<>(upperPickable); }
    public List<CardView> getLowerPickable() { return new ArrayList<>(lowerPickable); }
    public List<CardView> getUpperDisplay() { return new ArrayList<>(upperDisplay); }
    public List<CardView> getLowerDisplay() { return new ArrayList<>(lowerDisplay); }
    public List<TurnOrderEntryView> getTurnOrder() { return new ArrayList<>(turnOrder); }
    public List<EndGameScoreView> getFinalScores() { return new ArrayList<>(finalScores); }
    public List<LeaderboardEntryView> getLeaderboard() { return new ArrayList<>(leaderboard); }
    public List<OfferTileView> getAvailableOfferTiles() { return new ArrayList<>(availableOfferTiles); }
    public int getLeaderboardPlayerCount() { return leaderboardPlayerCount; }
    public int getMyLeaderboardPosition() { return myLeaderboardPosition; }
    public InteractionState getInteractionState() { return interactionState; }
    public String getAssignedColor() { return assignedColor; }
    public String getCurrentActor() { return currentActor; }
    public PlayerState getPlayerState(String nickname) { return playerStates.get(nickname); }
    public Set<String> getDisconnectedPlayers() { return Collections.unmodifiableSet(disconnectedPlayers); }

    /**
     * Read-only view of every {@link PlayerState} currently tracked.
     * Currently unused by the CLI (which iterates {@code turnOrder}
     * and looks each entry up via {@link #getPlayerState}); a JavaFX
     * view rendering a "players" pane will iterate this directly.
     */
    @SuppressWarnings("unused")
    public List<PlayerState> getAllPlayerStates() {
        return Collections.unmodifiableList(new ArrayList<>(playerStates.values()));
    }

    // ── Write API (each mutator fires onChanged) ───────────────────────────

    public void setNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            throw new IllegalArgumentException("nickname cannot be blank");
        }
        this.nickname = nickname;
        fireChanged();
    }

    public void setFood(int food) {
        this.food = food;
        fireChanged();
    }

    public void setPrestige(int prestige) {
        this.prestige = prestige;
        fireChanged();
    }

    public void setPickableCards(List<CardView> upperPickable, List<CardView> lowerPickable) {
        this.upperPickable = upperPickable == null ? List.of() : List.copyOf(upperPickable);
        this.lowerPickable = lowerPickable == null ? List.of() : List.copyOf(lowerPickable);
        fireChanged();
    }

    /**
     * Updates the full visible board snapshot. Called whenever the
     * server pushes a {@code BOARD_ROWS_UPDATED} event — every card on
     * the physical board, including events and unaffordable buildings.
     * Use {@link #setPickableCards} for the filtered subset the player
     * is currently allowed to pick.
     */
    public void setBoardDisplay(List<CardView> upper, List<CardView> lower) {
        this.upperDisplay = upper == null ? List.of() : List.copyOf(upper);
        this.lowerDisplay = lower == null ? List.of() : List.copyOf(lower);
        fireChanged();
    }

    /**
     * Removes the first card whose name matches {@code cardName} from
     * the upper-row display. Called on {@code CARD_REMOVED_UPPER} so
     * the visible board stays in sync with the server between full
     * {@code BOARD_ROWS_UPDATED} snapshots. No-op if no match is found
     * (the snapshot already reflects the removal).
     */
    public void removeFromUpperDisplay(String cardName) {
        if (cardName == null || upperDisplay.isEmpty()) return;
        List<CardView> updated = new ArrayList<>(upperDisplay);
        for (int i = 0; i < updated.size(); i++) {
            CardView cv = updated.get(i);
            if (cv != null && cardName.equals(cv.name())) {
                updated.remove(i);
                this.upperDisplay = List.copyOf(updated);
                fireChanged();
                return;
            }
        }
    }

    /** Lower-row counterpart of {@link #removeFromUpperDisplay}. */
    public void removeFromLowerDisplay(String cardName) {
        if (cardName == null || lowerDisplay.isEmpty()) return;
        List<CardView> updated = new ArrayList<>(lowerDisplay);
        for (int i = 0; i < updated.size(); i++) {
            CardView cv = updated.get(i);
            if (cv != null && cardName.equals(cv.name())) {
                updated.remove(i);
                this.lowerDisplay = List.copyOf(updated);
                fireChanged();
                return;
            }
        }
    }

    public void setTurnOrder(List<TurnOrderEntryView> turnOrder) {
        this.turnOrder = turnOrder == null ? List.of() : List.copyOf(turnOrder);
        // Seed playerStates with everything we know at the start of the
        // game: nickname, color, starting food. Subsequent broadcast
        // events keep each entry up to date.
        for (TurnOrderEntryView entry : this.turnOrder) {
            PlayerState ps = playerStates.computeIfAbsent(entry.nickname(), PlayerState::new);
            ps.setColor(entry.color());
            ps.setFood(entry.food());
        }
        fireChanged();
    }

    public void setFinalScores(List<EndGameScoreView> scores) {
        this.finalScores = scores == null ? List.of() : List.copyOf(scores);
        fireChanged();
    }

    public void setLeaderboard(int playerCount, List<LeaderboardEntryView> entries, int myPosition) {
        this.leaderboardPlayerCount = playerCount;
        this.leaderboard = entries == null ? List.of() : List.copyOf(entries);
        this.myLeaderboardPosition = myPosition;
        fireChanged();
    }

    public void setAvailableOfferTiles(List<OfferTileView> tiles) {
        this.availableOfferTiles = tiles == null ? List.of() : List.copyOf(tiles);
        fireChanged();
    }

    public void setInteractionState(InteractionState interactionState) {
        this.interactionState = interactionState == null ? InteractionState.WAITING : interactionState;
        fireChanged();
    }

    public void setAssignedColor(String assignedColor) {
        this.assignedColor = assignedColor;
        fireChanged();
    }

    public void setCurrentActor(String currentActor) {
        this.currentActor = currentActor;
        fireChanged();
    }

    public void addDisconnectedPlayer(String nickname) {
        if (disconnectedPlayers.add(nickname)) {
            fireChanged();
        }
    }

    public void removeDisconnectedPlayer(String nickname) {
        if (disconnectedPlayers.remove(nickname)) {
            fireChanged();
        }
    }

    /**
     * Clears every match-specific field so the next render after the
     * player leaves the room (or the room is otherwise torn down) shows
     * a clean state. Player-state map and listener registrations are
     * reset; the local nickname is preserved because the same client
     * may immediately rejoin a different room.
     */
    public void resetForLobby() {
        this.food = 0;
        this.prestige = 0;
        this.upperPickable = List.of();
        this.lowerPickable = List.of();
        this.upperDisplay = List.of();
        this.lowerDisplay = List.of();
        this.turnOrder = List.of();
        this.finalScores = List.of();
        this.leaderboard = List.of();
        this.availableOfferTiles = List.of();
        this.leaderboardPlayerCount = 0;
        this.myLeaderboardPosition = 0;
        this.interactionState = InteractionState.WAITING;
        this.assignedColor = null;
        this.currentActor = null;
        this.disconnectedPlayers.clear();
        this.playerStates.clear();
        fireChanged();
    }

    /**
     * Get-or-create a PlayerState for incremental updates. Package-
     * private: only the EventApplier calls this. Note this method
     * does <em>not</em> fire {@code onChanged} — the caller is expected
     * to mutate the returned state and then call
     * {@link #notifyPlayerStateChanged()} once it's done batching.
     */
    PlayerState ensurePlayerState(String nickname) {
        return playerStates.computeIfAbsent(nickname, PlayerState::new);
    }

    /**
     * Explicit notification entry point for cases where the EventApplier
     * has mutated a {@link PlayerState} directly via {@link #ensurePlayerState}.
     */
    void notifyPlayerStateChanged() {
        fireChanged();
    }

    public void refreshTurnOrderFood() {
        List<TurnOrderEntryView> newOrder = new ArrayList<>();
        for (TurnOrderEntryView entry : turnOrder) {
            PlayerState ps = playerStates.get(entry.nickname());
            int currentFood = (ps != null) ? ps.getFood() : entry.food();
            newOrder.add(new TurnOrderEntryView(
                    entry.position(),
                    entry.nickname(),
                    entry.color(),
                    currentFood
            ));
        }
        this.turnOrder = List.copyOf(newOrder);
        fireChanged();
    }

}