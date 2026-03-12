package it.polimi.ingsw.model.cards;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Base class for all cards in the game.
 * Each card belongs to an Era and a CardType, and may be pickable by a player.
 *
 * Effects are activated either immediately on pick ({@link #activateOnPickEffect})
 * or deferred to event resolution / end of game.
 */
public abstract class Card {

    private final CardType cardType;
    private final Era era;
    private final boolean pickable;

    protected Card(CardType cardType, Era era, boolean pickable) {
        this.cardType = cardType;
        this.era = era;
        this.pickable = pickable;
    }

    /**
     * Checks whether this card can be picked by the given player right now.
     * <ul>
     *   <li>{@link CharacterCard}: always {@code true}</li>
     *   <li>{@link BuildingCard}: {@code true} iff the player can afford it</li>
     *   <li>{@link EventCard}: always {@code false}</li>
     * </ul>
     */
    public abstract boolean isPickable(Player player);

    /**
     * Activates the card's immediate on-pick effect.
     * Called by {@link it.polimi.ingsw.controller.phasees.PlayerController} after
     * the card has been added to the player's tribe.
     * Implementations with no immediate effect should be a no-op.
     *
     * Note: the player already has its {@link it.polimi.ingsw.controller.listener.PlayerListener}
     * wired directly, so any resource changes made here (via player.addFood etc.)
     * will automatically notify the listener.
     *
     * @param player the player who picked the card
     */
    public abstract void activateOnPickEffect(Player player);

    /**
     * Returns the food discount this card provides on building purchases.
     * Default is {@code 0}; overridden by {@link character.Constructor}.
     */
    public int givesDiscountOnBuildingAcquisto() {
        return 0;
    }

    public CardType getCardType() {
        return cardType;
    }

    public Era getEra() {
        return era;
    }

    public boolean isPickableFlag() {
        return pickable;
    }
}
