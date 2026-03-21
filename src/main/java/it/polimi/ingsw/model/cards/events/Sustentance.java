package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.EventCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;

import java.util.HashMap;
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
 *   <li>Players pay as much food as they can (they cannot choose to skip food to lose PP instead)</li>
 *   <li>For each character that could not be fed: the player loses {@code pointLostPerCharacter} PP</li>
 *   <li>Players always keep all their characters regardless of food</li>
 * </ul>
 *
 * This event is always resolved last in the round (priority = 1).
 */
public class Sustentance extends EventCard {

    //TODO inserire in config
    private final int pointLostPerCharacter;

    public Sustentance(CardType cardType, Era era, EventCardType eventCardType, int pointLostPerCharacter) {
        super(cardType, era, eventCardType);
        this.pointLostPerCharacter = pointLostPerCharacter;
    }

    public int getPointLostPerCharacter() {
        return pointLostPerCharacter;
    }

    /**
     * Sustentance always resolves last.
     */
    @Override
    public int getPriority() {
        return 100 + getEra().toNumber();
    }

    private static int foodNeeded(Player player) {
        int characters = player.getCharacterDeque().size();
        int discount = player.countCharactersByType(CharacterType.PICKER) * 3;
        discount += player.getCharacterDeque().stream()
                .mapToInt(c -> player.getBuildingDeque().stream()
                        .mapToInt(b -> b.getSustentanceDiscountPerCharacterOfType(c.getCharacterType()))
                        .sum())
                .sum();
        return Math.max(0, characters - discount);
    }

    @Override
    public void activateEffect(List<Player> players, DashBoardListener listener) {
        HashMap<Player, Integer> foodPaid = new LinkedHashMap<>();
        HashMap<Player, Integer> prestigeLost = new LinkedHashMap<>();
        for (Player p : players) {
            int totalToPay = foodNeeded(p);
            int canPay = Math.min(totalToPay, p.getFood());
            int remainsToPay = totalToPay - canPay;
            p.removeFood(canPay);
            if (remainsToPay > 0) {
                int lost = remainsToPay * getPointLostPerCharacter();
                p.removePrestige(lost);
                prestigeLost.put(p, lost);
            }else {
                prestigeLost.put(p, 0);
            }
            foodPaid.put(p, canPay);
        }
        if (listener != null) {
            listener.onSustentanceResolved(foodPaid, prestigeLost);
        }
    }
}
