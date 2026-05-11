package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.cards.character.Picker;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import it.polimi.ingsw.game.utility.ConfigLoader;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sustentance (Sostentamento) event card.
 * <p>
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

    private final int pointLostPerCharacter;

    public Sustentance(Era era, CardType cardType, EventCardType eventCardType, int pointLostPerCharacter) {
        super(era, cardType, eventCardType);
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
        int discount = Picker.countIn(player.getCharacterDeque()) * ConfigLoader.getInt("picker.bonus", 0);
        discount += player.getBuildingDeque().stream()
                .mapToInt(b -> b.getSustentanceDiscount(player.getCharacterDeque()))
                .sum();
        return Math.max(0, characters - discount);
    }

    @Override
    public void activateEffect(List<Player> players, List<DashBoardListener> listeners) {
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
        for (DashBoardListener __l : listeners) __l.onSustentanceResolved(foodPaid, prestigeLost);
    }
    @Override
    protected void addEventExtras(Map<String, String> extras) {
        extras.put("foodPerCharacter", "1");
        extras.put("prestigeLostPerCharacter", String.valueOf(pointLostPerCharacter));
    }
}
