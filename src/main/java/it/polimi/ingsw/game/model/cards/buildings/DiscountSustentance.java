package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.Collection;
import java.util.Map;
import java.util.function.Predicate;

/**
 * DiscountSustentance building.
 * During the Sustentance event, provides 1 food discount for each character
 * of {@code targetType} in the player's tribe.
 *
 * <p>The {@code targetType} label is exposed in {@link #getViewExtras}'s extras
 * so the CLI/UI can render the human-readable target (e.g. "ARTIST") without
 * having to round-trip through the predicate.
 */
public class DiscountSustentance extends BuildingCard {

    /**
     * The character type whose count reduces the Sustentance food cost.
     * Per game rules, can be ARTIST, INVENTOR, or PICKER.
     */
    private final Predicate<CharacterCard> matcher;
    /** Original character-type label from the JSON, exposed in {@link #getViewExtras}. */
    private final String targetType;

    /**
     * 5-arg constructor — kept for back-compat with tests that don't carry a
     * {@code targetType} label. The CardView extras will omit {@code targetType}.
     */
    public DiscountSustentance(Era era, CardType cardType, BuildingName name, int cost,
                               Predicate<CharacterCard> matcher) {
        super(era, cardType, name, cost);
        this.matcher = matcher;
        this.targetType = null;
    }

    public DiscountSustentance(Era era, CardType cardType, BuildingName name, int cost,
                               Predicate<CharacterCard> matcher, String targetType) {
        super(era, cardType, name, cost);
        this.matcher = matcher;
        this.targetType = targetType;
    }

    public DiscountSustentance(Era era, CardType cardType, BuildingName name, int cost,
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
