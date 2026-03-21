package it.polimi.ingsw.model.cards;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;

import java.util.List;

/**
* Base class for all Event cards (Hunt, Ritual, Paintings, Sustentance).
*
* Event cards are never pickable — they sit in the rows and are resolved
* automatically at end of round by {@link it.polimi.ingsw.model.dashboard.Dashboard#resolveEvents}.
*
* <h3>Resolution order (from rulebook)</h3>
* "Nel caso in cui tra gli eventi ci fosse il Sostentamento, risolvetelo per ultimo.
*  Nel raro caso in cui dobbiate risolvere due eventi dello stesso tipo nello stesso
*  round, risolveteli in ordine di Era."
*
* This is encoded in {@link #getPriority()}:
* <ul>
*   <li>Non-Sustentance events: priority = Era.toNumber() (1, 2, or 3).
*       Era I before Era II when two events of the same type appear.</li>
*   <li>Sustentance: priority = 100 + Era.toNumber() — always after everything else.</li>
* </ul>
*
* BUG FIX: previous base implementation returned {@code 0} for all non-Sustentance
* events, making same-type era ordering undefined. Sustentance returned
* {@code getEra().toNumber()} (1–3), which collided with the non-Sustentance
* priority values once those were fixed to use era numbers.
*/
public abstract class EventCard extends Card {

    private final EventCardType eventCardType;

    protected EventCard(CardType cardType, Era era, EventCardType eventCardType) {
        super(cardType, era);
        this.eventCardType = eventCardType;
    }

    /** Event cards can never be picked by a player. */
    @Override
    public final boolean isPickable(Player player) {
        return false;
    }
    /**
     * Resolution priority for end-of-round ordering.
     * Returns {@code 1} for Sustentance (always last), {@code 0} for all others.
     */
    public int getPriority() {
        return getEra().toNumber();
    }

    /**
     * Resolves this event for all players and notifies the listener.
     *
     * @param players  all active players
     * @param listener the dashboard listener to notify with the resolution summary
     */
    public abstract void activateEffect(List<Player> players, DashBoardListener listener);

    public EventCardType getEventCardType() { return eventCardType; }
}
