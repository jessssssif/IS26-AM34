package it.polimi.ingsw.game.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.buildings.*;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.function.Predicate;

public class BuildingFactory {

    public static BuildingCard create(BuildingName name, Era era, JsonNode node) {
        switch (name) {
            case SET6CHARACTER:
                return new Set6Characters(
                        era, CardType.BUILDING, BuildingName.SET6CHARACTER, node.get("cost").asInt(), node.get("food").asInt());
            case DISCOUNT_SUSTENTANCE:
                return new DiscoutSustentance(
                        era, CardType.BUILDING, BuildingName.DISCOUNT_SUSTENTANCE,
                        node.get("cost").asInt(),
                        matcherFor(node.get("targetType").asText()));
            case ENDING6CHARACTER:
                return new Ending6Character(
                        era, CardType.BUILDING, BuildingName.ENDING6CHARACTER,
                        node.get("cost").asInt());
            case ENDING_BOOST:
                return new EndingBoost(
                        era, CardType.BUILDING, BuildingName.ENDING_BOOST,
                        node.get("cost").asInt());
            case ENDING_CHARACTERS:
                return new EndingCharacters(
                        era, CardType.BUILDING, BuildingName.ENDING_CHARACTERS,
                        node.get("cost").asInt(),
                        node.get("ppPerCharacter").asInt(),
                        matcherFor(node.get("targetType").asText()));
            case EXTRA_TURN:
                return new ExtraTurn(
                        era, CardType.BUILDING, BuildingName.EXTRA_TURN,
                        node.get("cost").asInt());
            case HUNT_BOOST:
                return new HuntBoost(
                        era, CardType.BUILDING, BuildingName.HUNT_BOOST,
                        node.get("cost").asInt());
            case INVENTOR_PAIR:
                return new InvertorPair(
                        era, CardType.BUILDING, BuildingName.INVENTOR_PAIR,
                        node.get("cost").asInt(), node.get("food").asInt());
            case PAINTING_BOOST:
                return new PaintingBoost(
                        era, CardType.BUILDING, BuildingName.PAINTING_BOOST,
                        node.get("cost").asInt());
            case RITUAL_BOOST:
                return new RitualBoost(
                        era, CardType.BUILDING, BuildingName.RITUAL_BOOST,
                        node.get("cost").asInt());
            case RITUAL_SHIELD:
                return new RitualShield(
                        era, CardType.BUILDING, BuildingName.RITUAL_SHIELD,
                        node.get("cost").asInt());
            case SET_ENDING_POINTS:
                return new SetEndingPoints(
                        era, CardType.BUILDING, BuildingName.SET_ENDING_POINTS,
                        node.get("cost").asInt());
            case SHAMAN_DOMINANCE:
                return new ShamanDominance(
                        era, CardType.BUILDING, BuildingName.SHAMAN_DOMINANCE,
                        node.get("cost").asInt());
            case TOTEM_BONUS:
                return new TotemBonus(
                        era, CardType.BUILDING, BuildingName.TOTEM_BONUS,
                        node.get("cost").asInt());
            default:
                throw new IllegalArgumentException("Unknown BuildingName: " + name);
        }
    }

    private static Predicate<CharacterCard> matcherFor(String targetType) {
        switch (targetType) {
            case "HUNTER":      return CharacterCard::isHunter;
            case "ARTIST":      return CharacterCard::isArtist;
            case "CONSTRUCTOR": return CharacterCard::isConstructor;
            case "INVENTOR":    return CharacterCard::isInventor;
            case "PICKER":      return CharacterCard::isPicker;
            case "SHAMAN":      return CharacterCard::isShaman;
            default: throw new IllegalArgumentException("Unknown targetType: " + targetType);
        }
    }
}