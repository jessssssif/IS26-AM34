package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * Client-facing snapshot of a single card on the dashboard or in a
 * player's tribe. Carries enough information to render a meaningful
 * description in the CLI without a second round-trip to the server.
 *
 * <p>Three kinds of cards exist: {@code CHARACTER}, {@code BUILDING},
 * {@code EVENT}. The {@code extras} map carries kind-specific fields
 * (e.g. {@code "meal"} for Hunters, {@code "stars"} for Shamans,
 * {@code "discount"} for Constructors, {@code "icon"} for Inventors,
 * {@code "cost"} for Buildings, {@code "prestige"} for Events).
 * Common fields ({@code food}, {@code prestige}) are exposed at the
 * top level when they apply.
 *
 * <p>{@code food} and {@code prestige} are nullable: not every card
 * has them. {@code -1} would be ambiguous, hence the boxed
 * {@link Integer}.
 */
public record CardView(
        String name,
        String kind,
        String era,
        Integer food,
        Integer prestige,
        Map<String, String> extras
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
