package it.polimi.ingsw.client.match;

import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * Client-side in-game state. Observable: mutators fire onChanged on
 * registered listeners. CopyOnWriteArrayList lets a listener detach
 * itself from inside onChanged without ConcurrentModificationException.
 */
public class ClientMatchModel {

    public enum InteractionState {
        WAITING,
        CHOOSING_COLOR,
        PLACE_TOTEM,
        TURN_ACTION,
        EXTRA_TURN_ACTION,
        WAITING_NEXT_ROUND_ACK,
        GAME_ENDED,
        SUSPENDED
    }

    private String nickname;
    private int food;
    private int prestige;
    // *Pickable: legally pickable. *Display: every card on the board (events / unaffordable included).
    private List<CardView> upperPickable = List.of();
    private List<CardView> lowerPickable = List.of();
    // Picks left in TURN_ACTION / EXTRA_TURN_ACTION — pushed by the server
    // so the view renders dynamic prompts without inferring from list deltas.
    private int remainingUpperPicks = 0;
    private int remainingLowerPicks = 0;
    private String currentEraName = "I";
    private int currentRound = 1;
    // Resolution-phase overlay (HUNT, RITUAL, PAINTINGS, SUSTENTANCE).
    // Null title = overlay hidden. Lines are pre-formatted, one per row.
    private final List<EventBlock> eventOverlayBlocks = new ArrayList<>();
    private List<String> pendingNextRoundAcks = List.of();
    private boolean myAckSent = false;

    public record EventBlock(String title, List<String> lines) implements java.io.Serializable {
        public EventBlock {
            lines = List.copyOf(lines);
        }
    }
    private List<CardView> upperDisplay = List.of();
    private List<CardView> lowerDisplay = List.of();
    private List<TurnOrderEntryView> turnOrder = List.of();
    private List<EndGameScoreView> finalScores = List.of();
    private List<LeaderboardEntryView> leaderboard = List.of();
    private List<OfferTileView> availableOfferTiles = List.of();
    private int leaderboardPlayerCount = 0;
    private int myLeaderboardPosition = 0;
    private InteractionState interactionState = InteractionState.WAITING;
    private String currentEraName = "I";
    private int    currentRound   = 1;
    private String assignedColor;
    private final Set<String> assignedColors = new LinkedHashSet<>();
    private String currentActor;
    private final Set<String> disconnectedPlayers = new HashSet<>();

    private final Map<String, PlayerState> playerStates = new LinkedHashMap<>();
    private final List<ModelListener> listeners = new CopyOnWriteArrayList<>();

    public ClientMatchModel(String nickname) {
        // Canonical form: aligns with the server-side normalisation and with
        // every isForMe filter on incoming events.
        this.nickname = IdentityNormalizer.normalizeNickname(nickname);
    }

    // ── Observer registration ──────────────────────────────────────────────

    public void addListener(ModelListener listener) {
        if (listener != null) listeners.add(listener);
    }

    @SuppressWarnings("unused") // JavaFX scenes will need it
    public void removeListener(ModelListener listener) {
        listeners.remove(listener);
    }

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
    public int getRemainingUpperPicks() { return remainingUpperPicks; }
    public int getRemainingLowerPicks() { return remainingLowerPicks; }
    public String getCurrentEraName() { return currentEraName; }
    public int getCurrentRound() { return currentRound; }
    public List<EventBlock> getEventOverlayBlocks() { return List.copyOf(eventOverlayBlocks); }
    public List<String> getPendingNextRoundAcks() { return List.copyOf(pendingNextRoundAcks); }
    public boolean isMyAckSent() { return myAckSent; }
    public List<CardView> getUpperDisplay() { return new ArrayList<>(upperDisplay); }
    public List<CardView> getLowerDisplay() { return new ArrayList<>(lowerDisplay); }
    public List<TurnOrderEntryView> getTurnOrder() { return new ArrayList<>(turnOrder); }
    public List<EndGameScoreView> getFinalScores() { return new ArrayList<>(finalScores); }
    public List<LeaderboardEntryView> getLeaderboard() { return new ArrayList<>(leaderboard); }
    public List<OfferTileView> getAvailableOfferTiles() { return new ArrayList<>(availableOfferTiles); }
    public int getLeaderboardPlayerCount() { return leaderboardPlayerCount; }
    public int getMyLeaderboardPosition() { return myLeaderboardPosition; }
    public InteractionState getInteractionState() { return interactionState; }
    public String getCurrentEraName() { return currentEraName; }
    public int    getCurrentRound()   { return currentRound; }
    public String getAssignedColor() { return assignedColor; }
    public Set<String> getAssignedColors() { return Collections.unmodifiableSet(new LinkedHashSet<>(assignedColors)); }
    public String getCurrentActor() { return currentActor; }
    public PlayerState getPlayerState(String nickname) { return playerStates.get(nickname); }
    public Set<String> getDisconnectedPlayers() { return Collections.unmodifiableSet(disconnectedPlayers); }

    @SuppressWarnings("unused") // JavaFX players pane will iterate this
    public List<PlayerState> getAllPlayerStates() {
        return Collections.unmodifiableList(new ArrayList<>(playerStates.values()));
    }

    // ── Write API (each mutator fires onChanged) ───────────────────────────

    public void setNickname(String nickname) {
        this.nickname = IdentityNormalizer.normalizeNickname(nickname);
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
        this.upperPickable = List.copyOf(upperPickable);
        this.lowerPickable = List.copyOf(lowerPickable);
        fireChanged();
    }

    public void setRemainingPicks(int remainingUpper, int remainingLower) {
        this.remainingUpperPicks = Math.max(0, remainingUpper);
        this.remainingLowerPicks = Math.max(0, remainingLower);
        fireChanged();
    }

    public void setCurrentEraName(String eraName) {
        this.currentEraName = (eraName != null && !eraName.isBlank()) ? eraName : "-";
        this.currentRound = 1;
        fireChanged();
    }

    public void incrementRound() {
        this.currentRound++;
        fireChanged();
    }

    public void addEventBlock(String title, List<String> lines) {
        this.eventOverlayBlocks.add(new EventBlock(title, lines));
        fireChanged();
    }

    public void clearEventOverlay() {
        this.eventOverlayBlocks.clear();
        this.pendingNextRoundAcks = List.of();
        this.myAckSent = false;
        fireChanged();
    }

    public void setPendingNextRoundAcks(List<String> pending) {
        this.pendingNextRoundAcks = pending == null ? List.of() : List.copyOf(pending);
        fireChanged();
    }

    public void markMyAckSent() {
        this.myAckSent = true;
        fireChanged();
    }

    public void setBoardDisplay(List<CardView> upper, List<CardView> lower) {
        this.upperDisplay = List.copyOf(upper);
        this.lowerDisplay = List.copyOf(lower);
        fireChanged();
    }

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
        this.turnOrder = List.copyOf(turnOrder);
        for (TurnOrderEntryView entry : this.turnOrder) {
            PlayerState ps = playerStates.computeIfAbsent(entry.nickname(), PlayerState::new);
            ps.setColor(entry.color());
            ps.setFood(entry.food());
        }
        fireChanged();
    }

    public void setFinalScores(List<EndGameScoreView> scores) {
        this.finalScores = List.copyOf(scores);
        fireChanged();
    }

    public void setLeaderboard(int playerCount, List<LeaderboardEntryView> entries, int myPosition) {
        this.leaderboardPlayerCount = playerCount;
        this.leaderboard = List.copyOf(entries);
        this.myLeaderboardPosition = myPosition;
        fireChanged();
    }

    public void setAvailableOfferTiles(List<OfferTileView> tiles) {
        this.availableOfferTiles = List.copyOf(tiles);
        fireChanged();
    }

    public void setInteractionState(InteractionState interactionState) {
        this.interactionState = interactionState == null ? InteractionState.WAITING : interactionState;
        fireChanged();
    }

    public void setCurrentEraName(String eraName) {
        this.currentEraName = (eraName != null && !eraName.isBlank()) ? eraName : "-";
        this.currentRound = 1;
        fireChanged();
    }

    public void incrementRound() {
        this.currentRound++;
        fireChanged();
    }

    public void setAssignedColor(String assignedColor) {
        this.assignedColor = assignedColor;
        fireChanged();
    }

    public void setAssignedColors(Collection<String> colors) {
        this.assignedColors.clear();
        if (colors != null) this.assignedColors.addAll(colors);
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

    /** Clears match-specific state. Keeps nickname for room rejoins. */
    public void resetForLobby() {
        this.food = 0;
        this.prestige = 0;
        this.upperPickable = List.of();
        this.lowerPickable = List.of();
        this.remainingUpperPicks = 0;
        this.remainingLowerPicks = 0;
        this.currentEraName = "I";
        this.currentRound = 1;
        this.upperDisplay = List.of();
        this.lowerDisplay = List.of();
        this.turnOrder = List.of();
        this.finalScores = List.of();
        this.leaderboard = List.of();
        this.availableOfferTiles = List.of();
        this.leaderboardPlayerCount = 0;
        this.myLeaderboardPosition = 0;
        this.interactionState = InteractionState.WAITING;
        this.currentEraName = "I";
        this.currentRound = 1;
        this.assignedColor = null;
        this.assignedColors.clear();
        this.currentActor = null;
        this.disconnectedPlayers.clear();
        this.playerStates.clear();
        fireChanged();
    }

    // Package-private: EventApplier batches mutations on the returned state
    // then calls notifyPlayerStateChanged() once. Does NOT fire onChanged.
    PlayerState ensurePlayerState(String nickname) {
        return playerStates.computeIfAbsent(nickname, PlayerState::new);
    }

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
