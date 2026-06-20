package it.polimi.ingsw.game.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.buildings.*;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.function.Predicate;

/**
 * Builds {@link BuildingCard} instances from the JSON entries in
 * {@code /cards/buildings.json}. Every building constructor variant
 * receives the printed {@code basePrestige} read from the JSON
 * (defaulting to {@code 0} when the field is absent), so that the
 * end-game scoring correctly sums the printed PP and any per-subclass
 * effect (see {@link BuildingCard#calculateEndGamePrestige}).
 */
public class BuildingFactory {
    private BuildingFactory() { throw new AssertionError("utility class — do not instantiate"); }


    public static BuildingCard create(BuildingCardType name, Era era, JsonNode node) {
        int cost = node.get("cost").asInt();
        int basePrestige = readBasePrestige(node);
        return switch (name) {
            case SET6CHARACTER -> new Set6Characters(
                    era, CardType.BUILDING, BuildingCardType.SET6CHARACTER,
                    cost, node.get("food").asInt(), basePrestige);
            case DISCOUNT_SUSTENTANCE -> {
                String tgt = node.get("targetType").asText();
                yield new DiscountSustentance(
                        era, CardType.BUILDING, BuildingCardType.DISCOUNT_SUSTENTANCE,
                        cost, matcherFor(tgt), tgt, basePrestige);
            }
            case ENDING6CHARACTER -> new Ending6Character(
                    era, CardType.BUILDING, BuildingCardType.ENDING6CHARACTER,
                    cost, basePrestige);
            case ENDING_BOOST -> new EndingBoost(
                    era, CardType.BUILDING, BuildingCardType.ENDING_BOOST,
                    cost, basePrestige);
            case ENDING_CHARACTERS -> {
                String tgt = node.get("targetType").asText();
                yield new EndingCharacters(
                        era, CardType.BUILDING, BuildingCardType.ENDING_CHARACTERS,
                        cost,
                        node.get("ppPerCharacter").asInt(),
                        matcherFor(tgt),
                        tgt,
                        basePrestige);
            }
            case EXTRA_TURN -> new ExtraTurn(
                    era, CardType.BUILDING, BuildingCardType.EXTRA_TURN,
                    cost, basePrestige);
            case HUNT_BOOST -> new HuntBoost(
                    era, CardType.BUILDING, BuildingCardType.HUNT_BOOST,
                    cost, basePrestige);
            case INVENTOR_PAIR -> new InventorPair(
                    era, CardType.BUILDING, BuildingCardType.INVENTOR_PAIR,
                    cost, node.get("food").asInt(), basePrestige);
            case PAINTING_BOOST -> new PaintingBoost(
                    era, CardType.BUILDING, BuildingCardType.PAINTING_BOOST,
                    cost, basePrestige);
            case RITUAL_BOOST -> new RitualBoost(
                    era, CardType.BUILDING, BuildingCardType.RITUAL_BOOST,
                    cost, basePrestige);
            case RITUAL_SHIELD -> new RitualShield(
                    era, CardType.BUILDING, BuildingCardType.RITUAL_SHIELD,
                    cost, basePrestige);
            case SET_ENDING_POINTS ->
                    // SetEndingPoints uses the 5-arg constructor when JSON specifies
                    // basePrestige; otherwise the 4-arg constructor reads the default
                    // from config.properties (flat.prestige.bonus).
                    node.has("basePrestige")
                            ? new SetEndingPoints(era, CardType.BUILDING,
                                    BuildingCardType.SET_ENDING_POINTS, cost, basePrestige)
                            : new SetEndingPoints(era, CardType.BUILDING,
                                    BuildingCardType.SET_ENDING_POINTS, cost);
            case SHAMAN_DOMINANCE -> new ShamanDominance(
                    era, CardType.BUILDING, BuildingCardType.SHAMAN_DOMINANCE,
                    cost, basePrestige);
            case TOTEM_BONUS -> new TotemBonus(
                    era, CardType.BUILDING, BuildingCardType.TOTEM_BONUS,
                    cost, basePrestige);
        };
    }

    /** Reads the optional {@code basePrestige} field from a building JSON node, defaulting to 0. */
    private static int readBasePrestige(JsonNode node) {
        return node.has("basePrestige") ? node.get("basePrestige").asInt() : 0;
    }

    private static Predicate<CharacterCard> matcherFor(String targetType) {
        return switch (targetType) {
            case "HUNTER"      -> CharacterCard::isHunter;
            case "ARTIST"      -> CharacterCard::isArtist;
            case "CONSTRUCTOR" -> CharacterCard::isConstructor;
            case "INVENTOR"    -> CharacterCard::isInventor;
            case "PICKER"      -> CharacterCard::isPicker;
            case "SHAMAN"      -> CharacterCard::isShaman;
            default -> throw new IllegalArgumentException("Unknown targetType: " + targetType);
        };
    }
}
