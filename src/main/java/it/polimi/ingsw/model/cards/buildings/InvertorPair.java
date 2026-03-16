package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.Inventor;
import it.polimi.ingsw.model.enums.*;

import java.util.EnumMap;
import java.util.Map;

/**
 * InvertorPair building.
 * From the moment this building is acquired, grants {@code food} food each time
 * the player completes a new pair of Inventors sharing the same invention icon.
 * Pairs already owned at acquisition time do not count.
 */
public class InvertorPair extends BuildingCard {

    private final int food;
    private final Map<InventorIcon, Integer> iconCount = new EnumMap<>(InventorIcon.class);
    private int pairCompleted = 0;

    public InvertorPair(CardType type, Era era, BuildingName name, int food, int cost) {
        super(type, era, name, cost);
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
            if (c.getCharacterType() == CharacterType.INVENTOR) {
                Inventor inv = (Inventor) c;
                iconCount.merge(inv.getIcon(), 1, Integer::sum);
            }
        }
    }

    /**
     * Called by {@link Player#addCharacterCard} for every building owned.
     * Awards food whenever the newly added Inventor completes a new pair.
     */
    @Override
    public void onCharacterAdded(Player player, CharacterCard card) {
        if (card.getCharacterType() == CharacterType.INVENTOR) {
            Inventor inventor = (Inventor) card;
            int newCount = iconCount.merge(inventor.getIcon(), 1, Integer::sum);
            if (newCount % 2 == 0) {
                pairCompleted++;
                player.addFood(food);
            }
        }
    }

    public int getFood() {
        return food;
    }

    public Map<InventorIcon, Integer> getIconCount() {
        return iconCount;
    }

    public int getPairCompleted() {
        return pairCompleted;
    }
}