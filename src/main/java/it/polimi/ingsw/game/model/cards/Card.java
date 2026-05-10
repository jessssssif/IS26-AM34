package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.shared.match.view.CardView;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;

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
     * Returns the 1-based on-board position the player chose when this
     * card was sent over the wire as a stub, or {@code 0} when the card
     * is a real model object (RMI/identity match) or a stub built without
     * positional info.
     *
     * <p>Used by {@code GameStateController.resolveCard} as the
     * authoritative identifier when present, because {@code toString()}
     * on character cards collapses to the {@code characterType.name()} —
     * three Inventors with different icons all return {@code "INVENTOR"},
     * so name-based lookup picks the first match (= bug). Position is
     * unique by construction. Default {@code 0} keeps existing tests and
     * RMI fast-path callers working without changes.
     *
     * <p>Overridden by {@code CardStub} to return the position carried
     * on the {@code PICK_CARD}/{@code EXTRA_CARD_PICK} payload.
     */
    public int getPickPosition() { return 0; }

    /**
     * Builds a {@link CardView} snapshot of this card. Each subclass
     * knows the right shape of its own view (kind, name, per-kind
     * extras), so the conversion goes through normal polymorphic
     * dispatch — no {@code instanceof}, no central switch on the
     * type. Default implementation returns an {@code "UNKNOWN"}-kind
     * view: any subclass that wants to be visible on the client must
     * override.
     */
    public CardView toCardView() {
        String eraName = this.era == null ? null : this.era.name();
        return new CardView(
                toString(), "UNKNOWN", eraName, null, null,
                new LinkedHashMap<>());
    }

    public CardType getCardType() {
        return cardType;
    }

    public Era getEra() {
        return era;
    }
}
