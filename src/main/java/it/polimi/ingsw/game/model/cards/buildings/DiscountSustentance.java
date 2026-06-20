package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.Collection;
import java.util.Map;
import java.util.function.Predicate;

/**
 * DiscountSustentance building. Sustentance event: −1 food per tribe
 * character matching {@code targetType} (rule: ARTIST/INVENTOR/PICKER).
 */
public class DiscountSustentance extends BuildingCard {

    private final Predicate<CharacterCard> matcher;
    /** Original character-type label from the JSON, exposed in {@link #getViewExtras}. */
    private final String targetType;

    /**
     * 5-arg constructor — kept for back-compat with tests that don't carry a
     * {@code targetType} label. The CardView extras will omit {@code targetType}.
     */
    public DiscountSustentance(Era era, CardType cardType, BuildingCardType name, int cost,
                               Predicate<CharacterCard> matcher) {
        super(era, cardType, name, cost);
        this.matcher = matcher;
        this.targetType = null;
    }

    public DiscountSustentance(Era era, CardType cardType, BuildingCardType name, int cost,
                               Predicate<CharacterCard> matcher, String targetType) {
        super(era, cardType, name, cost);
        this.matcher = matcher;
        this.targetType = targetType;
    }

    public DiscountSustentance(Era era, CardType cardType, BuildingCardType name, int cost,
                               Predicate<CharacterCard> matcher, String targetType, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
        this.matcher = matcher;
        this.targetType = targetType;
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

    public String getTargetType() { return targetType; }

    @Override
    protected void addBuildingExtras(Map<String, String> extras) {
        if (targetType != null) {
            extras.put("targetType", targetType);
        }
    }

    @Override
    protected String getEffectDescription() {
        return "During Sustentance, -1 food cost per " + (targetType == null ? "matching character" : targetType) + " in your tribe.";
    }
}
