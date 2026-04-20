package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.Color;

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
    public Color setColor(Color color) {this.color = color;return color;}
}
