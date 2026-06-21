package it.polimi.ingsw.game.model.dashboard;

import java.util.List;

public class OfferTrace {
    private final List<OfferCard> offerCards;

    public  OfferTrace(List<OfferCard> offerCards) {
        this.offerCards = offerCards;
    }

    public List<OfferCard> getOfferCards() {return List.copyOf(offerCards);}

}
