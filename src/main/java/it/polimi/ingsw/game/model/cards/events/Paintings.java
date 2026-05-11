package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.cards.character.Artist;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Paintings (Pitture Rupestri) event card.
 * <p>
 * Resolution rules:
 * <ul>
 *   <li>If a player has {@code [0, penaltyThreshold]} Artists → loses {@code prestigeLoss} prestige</li>
 *   <li>If a player has {@code > penaltyThreshold} Artists → gains {@code prestigeGain} per Artist</li>
 * </ul>
 */
public class Paintings extends EventCard {

    /**
     * Maximum Artist count that still results in a prestige loss
     * (e.g. 1 → having 0 or 1 Artists causes a loss).
     */
    private final int penaltyThreshold;

    /** prestige lost if the player is at or below penaltyThreshold. */
    private final int prestigeLoss;

    /** prestige gained per Artist if the player is above penaltyThreshold. */
    private final int prestigeGain;

    public Paintings(Era era, CardType cardType, EventCardType eventCardType, int penaltyThreshold, int prestigeLoss, int prestigeGain) {
        super(era, cardType, eventCardType);
        this.penaltyThreshold = penaltyThreshold;
        this.prestigeLoss = prestigeLoss;
        this.prestigeGain = prestigeGain;
    }

    @Override
    public void activateEffect(List<Player> players, List<DashBoardListener> listeners) {
        Map<Player, Integer> prestigeChanged = new LinkedHashMap<>();
        for (Player p : players) {
            int artists = Artist.countIn(p.getCharacterDeque());
            int delta;
            if (artists <= penaltyThreshold) {
                // too few artists: lose prestige
                delta = -prestigeLoss;
                p.removePrestige(prestigeLoss);
            } else {
                // enough artists: gain PP per Artist
                delta = artists * prestigeGain;
                p.addPrestige(delta);
                // PaintingBoost buildings grant extra food per Artist
                int foodBonus = p.getPaintingFoodBonusFromBuildings();
                if (foodBonus > 0) {
                    p.addFood(foodBonus);
                }
            }
            prestigeChanged.put(p, delta);
        }
        for (DashBoardListener __l : listeners) __l.onPaintingsResolved(prestigeChanged);
    }

    @Override
    protected void addEventExtras(Map<String, String> extras) {
        extras.put("penaltyThreshold",         String.valueOf(penaltyThreshold));
        extras.put("prestigeLoss",       String.valueOf(prestigeLoss));
        extras.put("prestigePerArtist",  String.valueOf(prestigeGain));
    }

    public int getPenaltyThreshold() {
        return penaltyThreshold;
    }

    public int getPrestigeLoss() {
        return prestigeLoss;
    }

    public int getPrestigeGain() {
        return prestigeGain;
    }
}
