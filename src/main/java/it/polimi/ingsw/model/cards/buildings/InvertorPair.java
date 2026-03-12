package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.Inventor;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.InventorIcon;

import java.util.EnumMap;
import java.util.Map;

/**
 * InvertorPair building.
 * From the moment this building is acquired, grants 3 food each time the player
 * completes a new pair of Inventors with the same invention icon.
 * Pairs already completed at acquisition time do not count.
 *
 * Reacts to new characters via {@link #onCharacterAdded} (Observer pattern —
 * Player notifies all owned buildings when a new character is added).
 */
public class InvertorPair extends BuildingCard {

    /** Tracks how many Inventors of each icon have been added since this building was acquired. */
    private final Map<InventorIcon, Integer> iconCount = new EnumMap<>(InventorIcon.class);

    private static final int FOOD_PER_PAIR = 3;

    public InvertorPair(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
        for (InventorIcon icon : InventorIcon.values()) {
            iconCount.put(icon, 0);
        }
    }

    /**
     * Called by {@link Player#addCharacterCard} after each character is added.
     * If the new card is an Inventor, checks whether a new pair of the same icon
     * has been formed and awards 3 food if so.
     */
    @Override
    public void onCharacterAdded(Player player, CharacterCard card) {
        if (!(card instanceof Inventor inventor)) return;

        InventorIcon icon = inventor.getIcon();
        int newCount = iconCount.merge(icon, 1, Integer::sum);

        // A new pair is completed when count reaches 2, 4, 6, …
        if (newCount % 2 == 0) {
            player.addFood(FOOD_PER_PAIR);
        }
    }
}
