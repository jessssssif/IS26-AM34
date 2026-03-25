package it.polimi.ingsw.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.*;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.InventorIcon;

public class CharacterFactory {

    public static CharacterCard create(CharacterType type, Era era, int playersNumber, JsonNode node) {
        switch (type) {
            case HUNTER:
                return new Hunter(era, CardType.CHARACTER, type, playersNumber,
                        node.get("meal").asBoolean());
            case SHAMAN:
                return new Shaman(era, CardType.CHARACTER, type, playersNumber,
                        node.get("stars").asInt());
            case ARTIST:
                return new Artist(era, CardType.CHARACTER, type, playersNumber);
            case CONSTRUCTOR:
                return new Constructor(era, CardType.CHARACTER, type, playersNumber,
                        node.get("discount").asInt(),
                        node.get("prestige").asInt());
            case INVENTOR:
                return new Inventor(era, CardType.CHARACTER, type, playersNumber,
                        InventorIcon.valueOf(node.get("icon").asText()));
            case PICKER:
                return new Picker(era, CardType.CHARACTER, type, playersNumber,
                        node.get("discountOnFeedEvent").asInt());
            default:
                throw new IllegalArgumentException("Unknown CharacterType: " + type);
        }
    }
}