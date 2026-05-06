package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.EventCard;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Ritual Shamanic (Rituale Sciamanico) event card.
 * Resolution rules:
 * <ul>
 *   <li>Player(s) with the most Shaman star icons gain {@code ppForWinner} PP</li>
 *   <li>Player(s) with the fewest Shaman star icons lose {@code ppForLoser} PP
 *       (unless shielded by a RitualShield building)</li>
 *   <li>In a total tie (all players equal), everyone gains first, then loses</li>
 *   <li>RitualBoost building doubles PP for the sole winner</li>
 *   <li>ShamanDominance building adds 3 bonus stars (queried via {@link Player#countShamanStars()})</li>
 * </ul>
 */
public class Ritual extends EventCard {

    /** PP gained by the player(s) with the most star icons. */
    private final int gainPrestige;

    /** PP lost by the player(s) with the fewest star icons. */
    private final int losePrestige;

    public Ritual(Era era, CardType cardType, EventCardType eventCardType, int gainPrestige, int losePrestige) {
        super(era, cardType, eventCardType);
        this.gainPrestige = gainPrestige;
        this.losePrestige = losePrestige;
    }

    @Override
    public void activateEffect(List<Player> players, DashBoardListener listener) {
        int maxStars = Integer.MIN_VALUE;
        int minStars = Integer.MAX_VALUE;
        List<Player> winners = new ArrayList<>();
        List<Player> losers = new ArrayList<>();
        for (Player p : players) {
            int stars = p.countShamanStars();
            if (stars > maxStars) {
                maxStars = stars;
                winners.clear();
                winners.add(p);
            } else if (stars == maxStars) {
                winners.add(p);
            }
            if (stars < minStars) {
                minStars = stars;
                losers.clear();
                losers.add(p);
            } else if (stars == minStars) {
                losers.add(p);
            }
        }
        // Special case: all players tied → everyone wins then everyone loses
        if (winners.size() == players.size()) {
            for (Player p : players) {
                int award = gainPrestige;
                // RitualBoost: double if this player is the sole winner (unlikely in total tie > 1)
                for (BuildingCard b : p.getBuildingDeque()) {
                    award = b.applyRitualBoost(award, winners.size() == 1);
                }
                p.addPrestige(award);

                // RitualShield protects from loss even in total tie
                if (!p.hasRitualShield()) {
                    p.removePrestige(losePrestige);
                }
            }
        } else {
            // Add prestige to winner(s),
            for (Player w : winners) {
                    int award = gainPrestige;
                    // RitualBoost: double if this player is the sole winner
                    for (BuildingCard b : w.getBuildingDeque()) {
                        award = b.applyRitualBoost(award, winners.size() == 1);
                    }
                    w.addPrestige(award);
            }

            // RitualShield protects losers from prestige loss
            for (Player l : losers) {
                if (!l.hasRitualShield()) {
                    l.removePrestige(losePrestige);
                }
            }
        }

        if (listener != null) {
            listener.onRitualResolved(winners, losers, gainPrestige, losePrestige);
        }
    }
    @Override
    protected void addEventExtras(Map<String, String> extras) {
        extras.put("prestigeMajority", String.valueOf(gainPrestige));
        extras.put("prestigeMinority", String.valueOf(losePrestige));
    }
    public int getGainPrestige() {
        return gainPrestige;
    }

    public int getLosePrestige() {
        return losePrestige;
    }
}
