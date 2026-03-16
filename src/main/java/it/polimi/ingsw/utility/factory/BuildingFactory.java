package it.polimi.ingsw.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.buildings.*;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Factory for creating {@link BuildingCard} instances from JSON configuration nodes.
 */
public class BuildingFactory {

    public static BuildingCard create(BuildingName name, Era era, JsonNode node) {
        switch (name) {
            case SET6CHARACTER:
                return new Set6Characters(
                        era, node.get("food").asInt(),
                        node.get("cost").asInt());

            case DISCOUNT_SUSTENTANCE:
                return new DiscoutSustentance(
                        CardType.BUILDING, era, BuildingName.DISCOUNT_SUSTENTANCE,
                        node.get("cost").asInt(),
                        CharacterType.valueOf(node.get("targetType").asText()));

            case ENDING6CHARACTER:
                return new Ending6Character(
                        CardType.BUILDING, era, BuildingName.ENDING6CHARACTER,   // fixed: was ENDING_CHARACTERS
                        node.get("cost").asInt());

            case ENDING_BOOST:
                return new EndingBoost(
                        CardType.BUILDING, era, BuildingName.ENDING_BOOST,
                        node.get("cost").asInt());

            case ENDING_CHARACTERS:
                return new EndingCharacters(
                        CardType.BUILDING, era, BuildingName.ENDING_CHARACTERS,
                        node.get("cost").asInt(),
                        CharacterType.valueOf(node.get("targetType").asText()),
                        node.get("ppPerCharacter").asInt());

            case EXTRA_TURN:
                return new ExtraTurn(
                        CardType.BUILDING, era, BuildingName.EXTRA_TURN,
                        node.get("cost").asInt());

            case HUNT_BOOST:
                return new HuntBoost(
                        CardType.BUILDING, era, BuildingName.HUNT_BOOST,
                        node.get("cost").asInt());

            case INVENTOR_PAIR:
                return new InvertorPair(
                        CardType.BUILDING, era, BuildingName.INVENTOR_PAIR,
                        node.get("food").asInt(), node.get("cost").asInt());

            case PAINTING_BOOST:
                return new PaintingBoost(
                        CardType.BUILDING, era, BuildingName.PAINTING_BOOST,
                        node.get("cost").asInt());

            case RITUAL_BOOST:
                return new RitualBoost(
                        CardType.BUILDING, era, BuildingName.RITUAL_BOOST,
                        node.get("cost").asInt());

            case RITUAL_SHIELD:
                return new RitualShield(
                        CardType.BUILDING, era, BuildingName.RITUAL_SHIELD,
                        node.get("cost").asInt());

            case SET_ENDING_POINTS:
                return new SetEndingPoints(
                        CardType.BUILDING, era, BuildingName.SET_ENDING_POINTS,
                        node.get("cost").asInt());

            case SHAMAN_DOMINANCE:
                return new ShamanDominance(
                        CardType.BUILDING, era, BuildingName.SHAMAN_DOMINANCE,
                        node.get("cost").asInt());

            case TOTEM_BONUS:
                return new TotemBonus(
                        CardType.BUILDING, era, BuildingName.TOTEM_BONUS,
                        node.get("cost").asInt());

            default:
                throw new IllegalArgumentException("Unknown BuildingName: " + name);
        }
    }
}
