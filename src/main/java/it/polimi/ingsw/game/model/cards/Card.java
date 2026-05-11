package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Base class for all cards in the game.
 * <p><b>isPickable contract:</b> MUST NOT throw — used both for validation
 * at pick-time and for broadcasting the pickable state to clients before
 * any move is made. Implementations must only query {@code player} state
 * through non-throwing getters.
 * Effects are activated either immediately on pick ({@link #activateOnPickEffect})
 * or deferred to event resolution / end of game.
 */
public abstract class Card implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Era era;
    private final CardType cardType;

    public Card(Era era, CardType cardType) {
        this.era = era;
        this.cardType = cardType;
    }

    /**
     * Returns whether this card can currently be picked by {@code player}.
     * <ul>
     *   <li>{@link CharacterCard}: always {@code true}</li>
     *   <li>{@link BuildingCard}: {@code true} iff the player can afford it (food >= effective cost)</li>
     *   <li>{@link EventCard}: always {@code false}</li>
     * </ul>
     * <b>Must not throw.</b> Called proactively to build pickable-state JSON
     * sent to clients after every pick and after every dashboard refresh.
     */
    public abstract boolean isPickable(Player player);

    /**
     * Activates the card's immediate on-pick effect.
     * Called by {@link it.polimi.ingsw.game.controller.phases.PlayerController} after
     * the card has been added to the player's tribe.
     * Implementations with no immediate effect should be a no-op.
     * Note: the player already has its {@link it.polimi.ingsw.game.controller.listener.PlayerListener}
     * wired directly, so any resource changes made here (via player.addFood etc.)
     * will automatically notify the listener.
     *
     * @param player the player who picked the card
     */
    public void activateOnPickEffect(Player player) {
        // no-op by default
    }

    /**
     * Returns the food discount this card provides on building purchases.
     * Default is {@code 0}; overridden by Constructors.
     */
    public int givesDiscountOnBuildingPurchase() {
        return 0;
    }

    public boolean isBuildingCard() { return false; }
    public boolean isCharacterCard() { return false; }
    public boolean isEventCard() { return false; }

    /**
     * Canonical, stable name used as the card identifier on the wire and
     * in event payloads. Subclasses return the matching enum name (e.g.
     * {@code characterType.name()} for characters, {@code name.name()} for
     * buildings). {@code toString()} forwards to this method.
     */
    public abstract String getNormalName();

    @Override
    public String toString() { return getNormalName(); }

    /**
     * Returns the per-subclass key/value pairs that contribute to the
     * client-facing snapshot of this card. Each subclass owns its own
     * shape (cost, era values, character extras, ...) through normal
     * polymorphic dispatch — no central switch on the type. The
     * conversion to a wire object happens in the view layer; the model
     * only exposes the data.
     */
    public Map<String, String> getViewExtras() {
        return new LinkedHashMap<>();
    }

    public CardType getCardType() {
        return cardType;
    }

    public Era getEra() {
        return era;
    }
}
