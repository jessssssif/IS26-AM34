package it.polimi.ingsw.game.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.cards.events.*;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;

public class EventFactory {
    private EventFactory() { throw new AssertionError("utility class — do not instantiate"); }


    public static EventCard create(EventCardType type, Era era, JsonNode node) {
        return switch (type) {
            case HUNT -> new Hunt(era, CardType.EVENT, type,
                    node.get("prestige").asInt());
            case RITUAL -> new Ritual(era, CardType.EVENT, type,
                    node.get("gainPrestige").asInt(),
                    node.get("losePrestige").asInt());
            case PAINTINGS -> new Paintings(era, CardType.EVENT, type,
                    node.get("penaltyThreshold").asInt(),
                    node.get("prestigeLoss").asInt(),
                    node.get("prestigeGain").asInt());
            case SUSTENANCE -> new Sustentance(era, CardType.EVENT, type,
                    node.get("pointLostPerCharacter").asInt());
        };
    }
}