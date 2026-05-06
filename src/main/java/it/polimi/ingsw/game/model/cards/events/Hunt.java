package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.cards.EventCard;

import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Hunt event card.
 * <p>
 * For each player: food += hunters × foodPerHunter (+ building bonuses),
 * prestige += hunters × ppPerHunter (+ building bonuses).
 * Building bonuses from {@link it.polimi.ingsw.game.model.cards.buildings.HuntBoost} are
 * queried via {@link Player#getHuntFoodBonusFromBuildings()} etc.
 */
public class Hunt extends EventCard {

    /** Prestige points awarded per Hunter in the tribe. */
    private final int prestige;

    public Hunt(Era era, CardType cardType, EventCardType eventCardType, int prestige) {
        super(era, cardType, eventCardType);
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
        Map<Player, Integer> foodGained = new HashMap<>();
        Map<Player, Integer> prestigeGained = new HashMap<>();

        for (Player p : players) {
            int hunters = Hunter.countIn(p.getCharacterDeque());
            int food = hunters * (1 + p.getHuntFoodBonusFromBuildings());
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
    @Override
    protected void addEventExtras(Map<String, String> extras) {
        extras.put("prestigePerHunter", String.valueOf(prestige));
    }
}