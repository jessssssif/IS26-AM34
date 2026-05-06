package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.controller.listener.DashBoardListener;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import it.polimi.ingsw.shared.match.view.CardView;
import java.util.LinkedHashMap;
import java.util.Map;


import java.util.List;

/**
* Base class for all Event cards (Hunt, Ritual, Paintings, Sustentance).
* Event cards are never pickable — they sit in the rows and are resolved
* automatically at end of round by {@link it.polimi.ingsw.game.model.dashboard.Dashboard#resolveEvents}.
* <h3>Resolution order (from rulebook)</h3>
* "Nel caso in cui tra gli eventi ci fosse il Sostentamento, risolvetelo per ultimo.
*  Nel raro caso in cui dobbiate risolvere due eventi dello stesso tipo nello stesso
*  round, risolveteli in ordine di Era."
* This is encoded in {@link #getPriority()}:
* <ul>
*   <li>Non-Sustentance events: priority = Era.toNumber() (1, 2, or 3).
*       Era I before Era II when two events of the same type appear.</li>
*   <li>Sustentance: priority = 100 + Era.toNumber() — always after everything else.</li>
* </ul>
*/
public abstract class EventCard extends Card {

    private final EventCardType eventCardType;

    public EventCard(Era era, CardType cardType, EventCardType eventCardType) {
        super(era, cardType);
        this.eventCardType = eventCardType;
    }

    @Override
    public boolean isEventCard() { return true; }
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
     * Resolves this event for all players and notifies the listener.* @param players  all active players
     * @param listener the dashboard listener to notify with the resolution summary
     */
    public abstract void activateEffect(List<Player> players, DashBoardListener listener);

    public EventCardType getEventCardType() {
        return eventCardType;
    }
    @Override
    public String toString() { return eventCardType.name(); }

    /**
     * Events expose their type name and era. They never carry
     * cost/food/prestige in the view — their effects are run-time
     * only, applied at end-of-round resolution.
     */
    @Override
    public final CardView toCardView() {
        Map<String, String> extras = new LinkedHashMap<>();
        addEventExtras(extras);
        String era = getEra() == null ? null : getEra().name();
        return new CardView(
                eventCardType.name(), "EVENT", era, null, null, extras);
    }

    /**
     * Hook for event subtypes to expose their per-Era values
     * (Sustentance.pointLostPerCharacter, Hunt.prestige, Ritual gain/lose, etc.).
     * Default no-op.
     */
    protected void addEventExtras(Map<String, String> extras) {
        // generic event: no extras
    }
}
