package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.*;
import java.util.EnumMap;
import java.util.Map;

/**
 * InventorPair building.
 * From the moment this building is acquired, grants {@code food} food each time
 * the player completes a new pair of Inventors sharing the same invention icon.
 * Pairs already owned at acquisition time do not count.
 */
public class InventorPair extends BuildingCard {

    private final int food;
    private final Map<InventorIcon, Integer> iconCount = new EnumMap<>(InventorIcon.class);

    public InventorPair(Era era, CardType cardType, BuildingCardType name, int cost, int food) {
        super(era, cardType, name, cost);
        this.food = food;
    }

    public InventorPair(Era era, CardType cardType, BuildingCardType name, int cost, int food, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
        this.food = food;
    }

    /**
     * Called once by {@link Player#addBuildingCard} right after this building is added.
     * Pre-populates {@code iconCount} with Inventors already owned so that
     * pre-existing pairs are never rewarded.
     */
    @Override
    public void onBuildingAdded(Player player) {
        for (CharacterCard c : player.getCharacterDeque()) {
            InventorIcon icon = c.getIcon();
            if (icon != null) {
                iconCount.merge(icon, 1, Integer::sum);
            }
        }
    }

    /**
     * Called by {@link Player#addCharacterCard} for every building owned.
     * Awards food whenever the newly added Inventor completes a new pair.
     */
    @Override
    public void onCharacterAdded(Player player, CharacterCard card) {
        InventorIcon icon = card.getIcon();
        if (icon != null) {
            int newCount = iconCount.merge(icon, 1, Integer::sum);
            if (newCount % 2 == 0) {
                player.addFood(food);
            }
        }
    }
    @Override
    protected void addBuildingExtras(Map<String, String> extras) {
        extras.put("foodPerPair", String.valueOf(food));
    }
    public int getFood() {
        return food;
    }

    @Override
    protected String getEffectDescription() {
        return "Each new pair of Inventors with the same icon: +" + food + " food.";
    }
}
