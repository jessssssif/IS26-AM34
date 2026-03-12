package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.EventCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;

import java.util.ArrayList;
import java.util.List;

/**
 * Ritual Shamanic (Rituale Sciamanico) event card.
 *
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
    private final int ppForWinner;

    /** PP lost by the player(s) with the fewest star icons. */
    private final int ppForLoser;

    public Ritual(CardType cardType, Era era, boolean pickable,
                  EventCardType eventCardType, int ppForWinner, int ppForLoser) {
        super(cardType, era, pickable, eventCardType);
        this.ppForWinner = ppForWinner;
        this.ppForLoser = ppForLoser;
    }

    @Override
    public void activateEffect(List<Player> players, DashBoardListener listener) {
        int maxStars = players.stream()
                .mapToInt(Player::countShamanStars)
                .max()
                .orElse(0);
        int minStars = players.stream()
                .mapToInt(Player::countShamanStars)
                .min()
                .orElse(0);

        List<Player> winners = new ArrayList<>();
        List<Player> losers = new ArrayList<>();

        for (Player p : players) {
            if (p.countShamanStars() == maxStars) winners.add(p);
            if (p.countShamanStars() == minStars) losers.add(p);
        }

        // Special case: all players tied → everyone wins then everyone loses
        boolean totalTie = (winners.size() == players.size());

        // Award PP to winner(s)
        for (Player w : winners) {
            int pp = ppForWinner;
            // RitualBoost doubles PP only for the sole exclusive winner
            if (!totalTie && winners.size() == 1 && w.hasRitualBoost()) {
                pp *= 2;
            }
            w.addPrestige(pp);
        }

        // Deduct PP from loser(s), unless shielded
        for (Player l : losers) {
            if (!l.hasRitualShield()) {
                l.removePrestige(ppForLoser);
            }
        }

        listener.onRitualResolved(winners, losers, ppForWinner, ppForLoser);
    }

    public int getPpForWinner() { return ppForWinner; }
    public int getPpForLoser() { return ppForLoser; }
}
