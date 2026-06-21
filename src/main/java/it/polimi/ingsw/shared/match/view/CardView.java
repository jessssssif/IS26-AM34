package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * Wire snapshot of a card, built exclusively by {@link CardViewBuilder}
 * from a server-side {@code Card}. Appears throughout the
 * {@link it.polimi.ingsw.shared.match.VirtualView} contract: in board
 * updates ({@code "BOARD_ROWS_UPDATED"}, {@code "PICKABLE_UPDATED"}), pick
 * confirmations ({@code "CARD_PICKED"}, {@code "CHARACTER_ADDED"},
 * {@code "BUILDING_ADDED"}), and in
 * {@link PlayerSnapshotView}'s reconnection snapshot
 * ({@code "GAME_STATE_SNAPSHOT"}).
 *
 * @param name    the card's identity name (e.g. {@code HUNTER}, {@code CONSTRUCTOR})
 * @param kind    one of {@code "CHARACTER"}, {@code "BUILDING"}, {@code "EVENT"}
 *                (or {@code "UNKNOWN"} if {@link CardViewBuilder} cannot
 *                classify the source card)
 * @param era     the card's era (model {@code Era} name), or {@code null}
 *                if the card has none
 * @param food    the card's food value/cost, or {@code null} if not
 *                applicable to this card — boxed because not every card
 *                has a food value
 * @param prestige the card's prestige value, or {@code null} if not
 *                applicable to this card — boxed for the same reason as
 *                {@code food}
 * @param extras  kind-specific fields not covered by the common
 *                attributes above (e.g. {@code meal}, {@code stars},
 *                {@code discount}, {@code icon}, {@code cost},
 *                {@code prestige}), as produced by {@code Card.getViewExtras()}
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

    /**
     * Single-line CLI description, e.g.
     * {@code HUNTER (CHARACTER, era I, meal=true, playersNumber=4)}.
     * Fields that are {@code null} (no era/food/prestige) are omitted;
     * every entry of {@code extras} is appended as {@code key=value}.
     *
     * @return a human-readable one-line rendering of this card, never {@code null}
     */
    public String prettyFormat() {
        StringBuilder sb = new StringBuilder();
        sb.append(name == null ? "?" : name);
        sb.append(" (").append(kind == null ? "?" : kind);
        if (era != null) sb.append(", era ").append(era);
        if (food != null) sb.append(", food=").append(food);
        if (prestige != null) sb.append(", PP=").append(prestige);
        if (extras != null) {
            for (Map.Entry<String, String> e : extras.entrySet()) {
                sb.append(", ").append(e.getKey()).append("=").append(e.getValue());
            }
        }
        sb.append(")");
        return sb.toString();
    }
}
