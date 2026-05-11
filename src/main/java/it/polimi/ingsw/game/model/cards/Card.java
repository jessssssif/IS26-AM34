package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Base class for all cards. {@link #isPickable} must not throw — used
 * both at pick-time and to broadcast pickable state to clients.
 * Effects activate on pick ({@link #activateOnPickEffect}) or are
 * deferred to event resolution / end of game.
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
     * Pickability by {@code player}: Character always true; Building
     * iff affordable; Event always false. Must not throw — called on
     * every refresh to build the pickable state for clients.
     */
    public abstract boolean isPickable(Player player);

    /**
     * Immediate on-pick effect. Called by
     * {@link it.polimi.ingsw.game.controller.phases.PlayerController}
     * after adding to the tribe; default no-op. Resource changes here
     * propagate through the player's {@code PlayerListener}.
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
