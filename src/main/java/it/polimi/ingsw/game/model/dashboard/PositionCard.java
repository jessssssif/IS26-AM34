package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.model.enums.Color;

public class PositionCard {
    private final int foodBonus;
    private final int malus;
    private Color color;

    public PositionCard(int foodBonus, int malus, Color color) {
        this.foodBonus = foodBonus;
        this.malus = malus;
        this.color = color;
    }

    public int getFoodBonus() {return foodBonus;}
    public int getMalus() {return malus;}
    public Color getColor() {return color;}
    public Color setColor(Color color) {this.color = color;return color;}
}
