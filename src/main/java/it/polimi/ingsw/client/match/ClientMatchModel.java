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
        GAME_ENDED
    }

    private String nickname;
    private int food;
    private int prestige;
    private List<CardView> upperPickable = List.of();
    private List<CardView> lowerPickable = List.of();
    private List<TurnOrderEntryView> turnOrder = List.of();
    private List<EndGameScoreView> finalScores = List.of();
    private List<LeaderboardEntryView> leaderboard = List.of();
    private List<OfferTileView> availableOfferTiles = List.of();
    private int leaderboardPlayerCount = 0;
    private InteractionState interactionState = InteractionState.WAITING;
    private String assignedColor;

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
     * Detaches a previously registered listener. Currently unused by
     * the CLI client (which keeps its single view registered for the
     * whole session) but part of the Observer contract — a JavaFX
     * view dismounting a screen will need it.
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
    public List<TurnOrderEntryView> getTurnOrder() { return new ArrayList<>(turnOrder); }
    public List<EndGameScoreView> getFinalScores() { return new ArrayList<>(finalScores); }
    public List<LeaderboardEntryView> getLeaderboard() { return new ArrayList<>(leaderboard); }
    public List<OfferTileView> getAvailableOfferTiles() { return new ArrayList<>(availableOfferTiles); }
    public int getLeaderboardPlayerCount() { return leaderboardPlayerCount; }
    public InteractionState getInteractionState() { return interactionState; }
    public String getAssignedColor() { return assignedColor; }
    public PlayerState getPlayerState(String nickname) { return playerStates.get(nickname); }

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

    public void setLeaderboard(int playerCount, List<LeaderboardEntryView> entries) {
        this.leaderboardPlayerCount = playerCount;
        this.leaderboard = entries == null ? List.of() : List.copyOf(entries);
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
}
