package it.polimi.ingsw.server.middleware;


import java.io.Serial;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

/**
 * Lightweight {@link Card} stub created by the TCP/RMI handler when the client
 * sends only the card name (string) rather than a full serialised object.
 * <p>
 * <p>{@link it.polimi.ingsw.game.controller.GameStateController#handleCardPick}
 * uses {@link #toString()} to locate the real {@link Card} reference from the
 * dashboard before delegating to the phase controller. This stub is never
 * added to any player's tribe.</p>
 * <p>
 * <p>Serialisable through the parent {@link Card} (required for RMI transport).</p>
 */
public class CardStub extends Card {

    @Serial


    private static final long serialVersionUID = 1L;

    /** Card name carried across the wire — matched against {@code c.toString()}. */
    private final String name;
    /**
     * 1-based on-board position the player picked, or {@code 0} when
     * the request didn't carry one (legacy/test callers). When non-zero,
     * {@code GameStateController.resolveCard} uses it as the authoritative
     * identifier — names alone are not unique within a row (multiple
     * Inventors share the name "INVENTOR" and only the {@code icon} extra
     * distinguishes them).
     */
    private final int position;

    public CardStub(String name) {
        this(name, 0);
    }

    public CardStub(String name, int position) {
        // Placeholder Era/CardType — not used for routing. GameStateController
        // only uses toString() / identity / the real resolved object.
        super(Era.I, CardType.CHARACTER);
        this.name = name;
        this.position = position;
    }

    /** @return the on-board position carried by the wire request, or 0 if absent. */
    public int getPosition() { return position; }

    @Override
    public int getPickPosition() { return position; }

    /** Always pickable — resolution happens before pickability is enforced. */
    @Override public boolean isPickable(Player p) { return true; }

    /** Matches the format produced by the real card subclasses' toString(). */
    @Override public String toString() { return name; }
}
