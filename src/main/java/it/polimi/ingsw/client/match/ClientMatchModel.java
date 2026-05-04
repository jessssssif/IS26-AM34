package it.polimi.ingsw.client.match;

import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight client-side in-game state container.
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
    private List<String> upperPickable = List.of();
    private List<String> lowerPickable = List.of();
    private List<TurnOrderEntryView> turnOrder = List.of();
    private List<EndGameScoreView> finalScores = List.of();
    private List<LeaderboardEntryView> leaderboard = List.of();
    private int leaderboardPlayerCount = 0;
    private InteractionState interactionState = InteractionState.WAITING;
    private String assignedColor;

    public ClientMatchModel(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            throw new IllegalArgumentException("nickname cannot be blank");
        }
        this.nickname = nickname;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            throw new IllegalArgumentException("nickname cannot be blank");
        }
        this.nickname = nickname;
    }

    public void setFood(int food) {
        this.food = food;
    }

    public void setPrestige(int prestige) {
        this.prestige = prestige;
    }

    public void setPickableCards(List<String> upperPickable, List<String> lowerPickable) {
        this.upperPickable = upperPickable == null ? List.of() : List.copyOf(upperPickable);
        this.lowerPickable = lowerPickable == null ? List.of() : List.copyOf(lowerPickable);
    }

    public void setTurnOrder(List<TurnOrderEntryView> turnOrder) {
        this.turnOrder = turnOrder == null ? List.of() : List.copyOf(turnOrder);
    }

    public void setFinalScores(List<EndGameScoreView> scores) {
        this.finalScores = scores == null ? List.of() : List.copyOf(scores);
    }

    public void setLeaderboard(int playerCount, List<LeaderboardEntryView> entries) {
        this.leaderboardPlayerCount = playerCount;
        this.leaderboard = entries == null ? List.of() : List.copyOf(entries);
    }

    public int getFood() {
        return food;
    }

    public int getPrestige() {
        return prestige;
    }

    public List<String> getUpperPickable() {
        return new ArrayList<>(upperPickable);
    }

    public List<String> getLowerPickable() {
        return new ArrayList<>(lowerPickable);
    }

    public List<TurnOrderEntryView> getTurnOrder() {
        return new ArrayList<>(turnOrder);
    }

    public List<EndGameScoreView> getFinalScores() {
        return new ArrayList<>(finalScores);
    }

    public List<LeaderboardEntryView> getLeaderboard() {
        return new ArrayList<>(leaderboard);
    }

    public int getLeaderboardPlayerCount() {
        return leaderboardPlayerCount;
    }

    public InteractionState getInteractionState() {
        return interactionState;
    }

    public void setInteractionState(InteractionState interactionState) {
        this.interactionState = interactionState == null ? InteractionState.WAITING : interactionState;
    }

    public String getAssignedColor() {
        return assignedColor;
    }

    public void setAssignedColor(String assignedColor) {
        this.assignedColor = assignedColor;
    }
}
