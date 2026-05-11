package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.Map;
import java.util.function.Predicate;

/**
 * EndingCharacters building.
 * At end of game, grants {@code prestigePerCharacter} for each character of {@code targetType}
 * in the player's tribe, plus the printed {@code basePrestige} on the card.
 *
 * <p>The rulebook example (page 7) shows a card with 8 printed PP plus
 * 3 PP per Hunter — modelled here as {@code basePrestige=8} and
 * {@code prestigePerCharacter=3}.
 */
public class EndingCharacters extends BuildingCard {

    /** PP awarded per character of {@code targetType}. */
    private final int prestigePerCharacter;
    /** Predicate used at run-time to count matching characters. */
    private final Predicate<CharacterCard> matcher;
    /** Original character-type label from the JSON, exposed in {@link #getViewExtras}. */
    private final String targetType;

    public EndingCharacters(Era era, CardType cardType, BuildingName name, int cost,
                            int prestigePerCharacter, Predicate<CharacterCard> matcher,
                            String targetType) {
        super(era, cardType, name, cost);
        this.prestigePerCharacter = prestigePerCharacter;
        this.matcher = matcher;
        this.targetType = targetType;
    }

    public EndingCharacters(Era era, CardType cardType, BuildingName name, int cost,
                            int prestigePerCharacter, Predicate<CharacterCard> matcher,
                            String targetType, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
        this.prestigePerCharacter = prestigePerCharacter;
        this.matcher = matcher;
        this.targetType = targetType;
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        long count = player.getCharacterDeque().stream()
                .filter(matcher)
                .count();
        return super.calculateEndGamePrestige(player) + (int) count * prestigePerCharacter;
    }

    public int getPrestigePerCharacter() { return prestigePerCharacter; }
    public String getTargetType() { return targetType; }

    @Override
    protected void addBuildingExtras(Map<String, String> extras) {
        extras.put("prestigePerCharacter", String.valueOf(prestigePerCharacter));
        if (targetType != null) {
            extras.put("targetType", targetType);
        }
    }

    @Override
    protected String getEffectDescription() {
        return "End of game: +" + prestigePerCharacter + " PP per " + (targetType == null ? "matching character" : targetType) + " in your tribe.";
    }
}
