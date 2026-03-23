package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.EventCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;
import it.polimi.ingsw.utility.ConfigLoader;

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

    /** Prestige points awarded per Hunter in the tribe. */
    private final int prestige;

    public Hunt(CardType cardType, Era era, EventCardType eventCardType, int prestige) {
        super(cardType, era, eventCardType);
        this.prestige = prestige;
    }

    public int getPrestige() {
        return prestige;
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
            int food = hunters * (ConfigLoader.getInt("extra.food", 0) + p.getHuntFoodBonusFromBuildings());
            int points = hunters * (this.prestige + p.getHuntPrestigeBonusFromBuildings());
            // notifies PlayerListener
            p.addFood(food);
            p.addPrestige(points);
            foodGained.put(p, food);
            prestigeGained.put(p, points);
        }
        if (listener != null) {
            listener.onHuntResolved(foodGained, prestigeGained);
        }
    }
}
