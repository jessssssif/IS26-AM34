package it.polimi.ingsw.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.*;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.InventorIcon;

/**
 * Factory for creating {@link CharacterCard} instances from JSON configuration nodes.
 */
public class CharacterFactory {

    public static CharacterCard create(CharacterType type, Era era,
                                       int playersNumber, JsonNode node) {
        switch (type) {
            case HUNTER:
                return new Hunter(
                        CardType.CHARACTER, era, true, type, playersNumber,
                        node.get("meal").asBoolean());

            case SHAMAN:
                return new Shaman(
                        CardType.CHARACTER, era, true, type, playersNumber,
                        node.get("stars").asInt());

            case CONSTRUCTOR:
                return new Constructor(
                        CardType.CHARACTER, era, true, type, playersNumber,
                        node.get("discount").asInt(),
                        node.get("prestige").asInt());

            case INVENTOR:
                return new Inventor(
                        CardType.CHARACTER, era, true, type, playersNumber,
                        InventorIcon.valueOf(node.get("icon").asText()));

            case ARTIST:
                return new Artist(
                        CardType.CHARACTER, era, true, type, playersNumber);

            case PICKER:
                return new Picker(
                        CardType.CHARACTER, era, true, type, playersNumber,
                        node.get("discountOnFeedEvent").asInt());

            default:
                throw new IllegalArgumentException("Unknown CharacterType: " + type);
        }
    }
}
