package it.polimi.ingsw.game.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.cards.events.*;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;

public class EventFactory {

    public static EventCard create(EventCardType type, Era era, JsonNode node) {
        switch (type) {
            case HUNT:
                return new Hunt(era, CardType.EVENT, type,
                        node.get("prestige").asInt());
            case RITUAL:
                return new Ritual(era, CardType.EVENT, type,
                        node.get("gainPrestige").asInt(),
                        node.get("losePrestige").asInt());
            case PAINTINGS:
                return new Paintings(era, CardType.EVENT, type,
                        node.get("maxArtists").asInt(),
                        node.get("prestigeLoss").asInt(),
                        node.get("prestigeGain").asInt());
            case SUSTENANCE:
                return new Sustentance(era, CardType.EVENT, type,
                        node.get("pointLostPerCharacter").asInt());
            default:
                throw new IllegalArgumentException("Unknown EventCardType: " + type);
        }
    }
}