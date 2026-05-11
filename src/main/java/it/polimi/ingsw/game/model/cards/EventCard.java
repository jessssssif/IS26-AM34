package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.controller.listener.DashBoardListener;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import java.util.LinkedHashMap;
import java.util.Map;


import java.util.List;

/**
 * Base class for Event cards (Hunt, Ritual, Paintings, Sustentance).
 * Never pickable; resolved at end of round by
 * {@link it.polimi.ingsw.game.model.dashboard.Dashboard#resolveEvents}.
 * {@link #getPriority()} encodes the rulebook order: by Era, with
 * Sustentance always last (priority = 100 + Era).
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
     * Resolves this event for all players and notifies every registered
     * dashboard listener with the resolution summary.
     *
     * @param players   all active players
     * @param listeners the dashboard listeners to notify
     */
    public abstract void activateEffect(List<Player> players, List<DashBoardListener> listeners);

    public EventCardType getEventCardType() {
        return eventCardType;
    }
    @Override
    public String getNormalName() { return eventCardType.name(); }

    /**
     * Events expose their type-specific extras only — their effects
     * are applied at end-of-round resolution.
     */
    @Override
    public final Map<String, String> getViewExtras() {
        Map<String, String> extras = new LinkedHashMap<>();
        addEventExtras(extras);
        return extras;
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
