package it.polimi.ingsw.game.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.character.*;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.InventorIcon;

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