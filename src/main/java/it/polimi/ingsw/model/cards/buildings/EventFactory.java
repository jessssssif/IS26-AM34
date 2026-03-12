package it.polimi.ingsw.model.cards.buildings;

import com.fasterxml.jackson.databind.JsonNode;
import it.polimi.ingsw.model.cards.EventCard;
import it.polimi.ingsw.model.cards.events.Hunt;
import it.polimi.ingsw.model.cards.events.Paintings;
import it.polimi.ingsw.model.cards.events.Ritual;
import it.polimi.ingsw.model.cards.events.Sustentance;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;

/**
 * Factory for creating {@link EventCard} instances from JSON configuration nodes.
 * Each event type reads its specific parameters from the node.
 */
public class EventFactory {

    public static EventCard create(EventCardType type, Era era, JsonNode node) {
        switch (type) {
            case HUNT:
                return new Hunt(
                        CardType.EVENT, era, false, type,
                        node.get("prestige").asInt());

            case PAINTINGS:
                return new Paintings(
                        CardType.EVENT, era, false, type,
                        node.get("maxArtists").asInt(),
                        node.get("prestigeLoss").asInt(),
                        node.get("prestigeGain").asInt());
            case RITUAL:
                return new Ritual(
                        CardType.EVENT, era, false, type,
                        node.get("gainPrestige").asInt(),
                        node.get("losePrestige").asInt());

            case SUSTENANCE:
                return new Sustentance(
                        CardType.EVENT, era, false, type,
                        node.get("pointLostPerCharacter").asInt());

            default:
                throw new IllegalArgumentException("Unknown EventCardType: " + type);
        }
    }
}
