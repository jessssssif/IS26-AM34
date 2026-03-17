package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.enums.Color;

import java.util.ArrayList;
import java.util.List;

public class PositionCard {
    private int foodBonus;
    private int malus;
    private Color color;

    private List<Player> playerOrder;

    public PositionCard(int foodBonus, int malus, Color color) {
        this.foodBonus = foodBonus;
        this.malus = malus;
        this.color = color;
        this.playerOrder = new ArrayList<>();
    }

    public int getFoodBonus() {return foodBonus;}

    public int getMalus() {return malus;}

    public Color getColor() {return color;}

    public List<Player> getPlayerOrder() {return playerOrder;}

    public Color setColor(Color color) {this.color = color;return color;}

    public List<Player> setPlayerOrder(List<Player> playerOrder) {this.playerOrder = playerOrder; return playerOrder;}




}
