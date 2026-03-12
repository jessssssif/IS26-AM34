package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.EventCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hunt event card.
 *
 * For each player: food += hunters × foodPerHunter (+ building bonuses),
 * prestige += hunters × ppPerHunter (+ building bonuses).
 * Building bonuses from {@link it.polimi.ingsw.model.cards.buildings.HuntBoost} are
 * queried via {@link Player#getHuntFoodBonusFromBuildings()} etc.
 */
public class Hunt extends EventCard {

    /** Food awarded per Hunter in the tribe. */
    private final int foodPerHunter;

    /** Prestige points awarded per Hunter in the tribe. */
    private final int ppPerHunter;

    public Hunt(CardType cardType, Era era, boolean pickable,
                EventCardType eventCardType, int foodPerHunter, int ppPerHunter) {
        super(cardType, era, pickable, eventCardType);
        this.foodPerHunter = foodPerHunter;
        this.ppPerHunter = ppPerHunter;
    }

    /**
     * Resolves the Hunt for all players.
     * Each player gains food and prestige based on their Hunter count,
     * plus any bonus from HuntBoost buildings.
     */
    @Override
    public void activateEffect(List<Player> players, DashBoardListener listener) {
        Map<Player, Integer> foodGained = new LinkedHashMap<>();
        Map<Player, Integer> prestigeGained = new LinkedHashMap<>();

        for (Player p : players) {
            int hunters = p.countCharactersByType(CharacterType.HUNTER);

            int food = hunters * (foodPerHunter + p.getHuntFoodBonusFromBuildings());
            int pp = hunters * (ppPerHunter + p.getHuntPrestigeBonusFromBuildings());

            p.addFood(food);       // notifies PlayerListener
            p.addPrestige(pp);     // notifies PlayerListener

            foodGained.put(p, food);
            prestigeGained.put(p, pp);
        }

        listener.onHuntResolved(foodGained, prestigeGained);
    }

    public int getFoodPerHunter() { return foodPerHunter; }
    public int getPpPerHunter() { return ppPerHunter; }
}
