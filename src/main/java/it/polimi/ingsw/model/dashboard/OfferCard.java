package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.enums.CardChoice;
import it.polimi.ingsw.model.enums.Color;

import java.util.ArrayList;
import java.util.List;


//passare Listener
public class OfferCard {
    private Color color;
    private final int food;
    private final int letterOrder;
    /**
     * @param color          initial occupying color, typically {@code null}
     * @param food           food bonus on placement
     * @param letterOrder    position index on offer track
     * @param picksFromLower
     * @param picksFromUpper
     */
    public OfferCard(Color color, int food, int letterOrder, int picksFromLower, int picksFromUpper) {
        this.color = color;
        this.food = food;
        this.letterOrder = letterOrder;
        this.picksFromLower = picksFromLower;
        this.picksFromUpper = picksFromUpper;
    }
    private final int picksFromLower;
    private final int picksFromUpper;
    //for factory
    public List<CardChoice> getChoice() {
        List<CardChoice> c = new ArrayList<>();
        if (picksFromUpper > 0) c.add(CardChoice.UP);
        if (picksFromLower > 0) c.add(CardChoice.DOWN);
        return c;
    }
    public int getTotalPicks() {
        return picksFromUpper + picksFromLower;
    }

    public Color getColor() {return color;}

    public int getFood() {return food;}

    public int getLetterOrder() {return letterOrder;}

    public void setColor(Color color) {this.color = color;}

    public int getPicksFromLower() {
        return picksFromLower;
    }

    public int getPicksFromUpper() {
        return picksFromUpper;
    }
}
