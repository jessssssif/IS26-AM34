package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.enums.CardChoice;
import it.polimi.ingsw.model.enums.Color;

import java.util.List;


//passare Listener
public class OfferCard {
    private Color color;
    private final List<CardChoice> choice;
    private final int food;
    private final int letterOrder;

    //metodo rimuovi e metti giocatore
    public OfferCard(Color color, int food, int letterOrder) {
        this.color = color;
        this.food = food;
        this.letterOrder = letterOrder;
    }

    public Color getColor() {return color;}

    public int getFood() {return food;}

    public List<CardChoice> getChoice() {
        return choice;
    }

    public int getLetterOrder() {return letterOrder;}

    public void setColor(Color color) {this.color = color;}

    //metodo rimuovi e metti giocatore

}
