package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.EventCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sustentance (Sostentamento) event card.
 *
 * Resolution rules:
 * <ul>
 *   <li>Each player must pay 1 food per Character card in their tribe</li>
 *   <li>Picker cards and DiscountSustentance buildings reduce the food needed
 *       (queried via {@link Player#getFoodNeededForSustentance()})</li>
 *   <li>Players pay as much food as they can (they cannot choose to skip food to lose PP instead)</li>
 *   <li>For each character that could not be fed: the player loses {@code ppLostPerUnfedCharacter} PP</li>
 *   <li>Players always keep all their characters regardless of food</li>
 * </ul>
 *
 * This event is always resolved last in the round (priority = 1).
 */
public class Sustentance extends EventCard {

    /** PP lost for every character that could not be fed. */
    private final int ppLostPerUnfedCharacter;

    public Sustentance(CardType cardType, Era era, boolean pickable,
                       EventCardType eventCardType, int ppLostPerUnfedCharacter) {
        super(cardType, era, pickable, eventCardType);
        this.ppLostPerUnfedCharacter = ppLostPerUnfedCharacter;
    }

    /** Sustentance always resolves last. */
    @Override
    public int getResolutionPriority() {
        return 1;
    }

    @Override
    public void activateEffect(List<Player> players, DashBoardListener listener) {
        Map<Player, Integer> foodPaid = new LinkedHashMap<>();
        Map<Player, Integer> unfedCount = new LinkedHashMap<>();
        Map<Player, Integer> prestigeLost = new LinkedHashMap<>();

        for (Player p : players) {
            int foodNeeded = p.getFoodNeededForSustentance();
            int available = p.getFood();

            // Pay as much food as possible (cannot choose to save food)
            int paid = Math.min(available, foodNeeded);
            int unfed = foodNeeded - paid;

            p.removeFood(paid);       // notifies PlayerListener
            if (unfed > 0) {
                p.removePrestige(unfed * ppLostPerUnfedCharacter); // notifies PlayerListener
            }

            foodPaid.put(p, paid);
            unfedCount.put(p, unfed);
            prestigeLost.put(p, unfed * ppLostPerUnfedCharacter);
        }

        listener.onSustentanceResolved(foodPaid, unfedCount, prestigeLost);
    }

    public int getPpLostPerUnfedCharacter() {
        return ppLostPerUnfedCharacter;
    }
}
