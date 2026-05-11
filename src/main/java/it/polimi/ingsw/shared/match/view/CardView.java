package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * Wire snapshot of a card. Kind is {@code CHARACTER}/{@code BUILDING}/{@code EVENT};
 * {@code extras} carries kind-specific fields (meal, stars, discount,
 * icon, cost, prestige…). {@code food}/{@code prestige} boxed because
 * not every card has them.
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
