package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import java.util.Collection;
import java.util.function.Predicate;

/**
 *
 * DiscoutSustentance building.
 * During the Sustentance event, provides 1 food discount for each character
 * of {@code targetType} in the player's tribe.
 *
 */
public class DiscoutSustentance extends BuildingCard {

    /**
     * The character type whose count reduces the Sustentance food cost.
     * Per game rules, can be ARTIST, INVENTOR, or PICKER.
     */
    private final Predicate<CharacterCard> matcher;

    public DiscoutSustentance(Era era, CardType cardType, BuildingName name, int cost,  Predicate<CharacterCard> matcher) {
        super(era, cardType, name, cost);
        this.matcher = matcher;
    }

    /**
     * Returns 1 food discount per character of {@code targetType} during Sustentance.
     */
    @Override
    public int getSustentanceDiscount(Collection<CharacterCard> cards) {
        return (int) cards.stream()
                .filter(matcher)
                .count();
    }
}
