package it.polimi.ingsw.client.match;

import it.polimi.ingsw.shared.match.view.CardView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Live snapshot of one player's state. Built from incremental events
 * (FOOD_CHANGED, PRESTIGE_CHANGED, CHARACTER_ADDED, BUILDING_ADDED,
 * CARD_PICKED) so every client tracks every player locally and can
 * answer {@code show <nickname>} without a round-trip.
 *
 * <p>Mutable; owned by {@link ClientMatchModel}.
 */
public final class PlayerState {

    private final String nickname;
    private String color;
    private int food;
    private int prestige;
    private final List<CardView> collectedCards = new ArrayList<>();

    public PlayerState(String nickname) {
        this.nickname = nickname;
    }

    public String getNickname() { return nickname; }
    public String getColor() { return color; }
    public int getFood() { return food; }
    public int getPrestige() { return prestige; }
    public List<CardView> getCollectedCards() { return Collections.unmodifiableList(collectedCards); }

    void setColor(String color) { this.color = color; }
    void setFood(int food) { this.food = food; }
    void setPrestige(int prestige) { this.prestige = prestige; }
    /** Appends {@code card} to {@link #getCollectedCards()}; no-op if {@code card} is {@code null}. */
    void addCollectedCard(CardView card) { if (card != null) collectedCards.add(card); }
    /** Clears {@link #getCollectedCards()}, used when a {@code GAME_STATE_SNAPSHOT} replaces the full collection on reconnect. */
    void clearCollectedCards() { collectedCards.clear(); }
}
