package it.polimi.ingsw.model.cards;

import it.polimi.ingsw.Player;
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
 * {@link #getResolutionPriority()} controls ordering:
 * Sustentance returns 1 (always last); all others return 0.
 */
public abstract class EventCard extends Card {

    private final EventCardType eventCardType;

    protected EventCard(CardType cardType, Era era, boolean pickable, EventCardType eventCardType) {
        super(cardType, era, pickable);
        this.eventCardType = eventCardType;
    }

    /** Event cards can never be picked by a player. */
    @Override
    public final boolean isPickable(Player player) {
        return false;
    }

    /** No on-pick effect — event cards are never picked. */
    @Override
    public final void activateOnPickEffect(Player player) {
        // no-op
    }

    /**
     * Resolution priority for end-of-round ordering.
     * Returns {@code 1} for Sustentance (always last), {@code 0} for all others.
     */
    public int getResolutionPriority() {
        return 0;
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
