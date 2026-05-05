package it.polimi.ingsw.client.match;

import it.polimi.ingsw.shared.match.view.CardView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Live, mutable snapshot of a single player's state, kept by the
 * client. Built from incremental events (FOOD_CHANGED, PRESTIGE_CHANGED,
 * CHARACTER_ADDED, BUILDING_ADDED, CARD_PICKED) that the server
 * broadcasts to the whole room: every client therefore tracks every
 * player in the room and can answer {@code show <nickname>} from local
 * state, with no extra server round-trip.
 *
 * <p>Mutable on purpose. Ownership is the {@link ClientMatchModel} that
 * holds the {@code Map<String, PlayerState>} — nothing outside it should
 * mutate instances directly. Reads return a defensive copy of the
 * collected-cards list.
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
    void addCollectedCard(CardView card) { if (card != null) collectedCards.add(card); }
}
