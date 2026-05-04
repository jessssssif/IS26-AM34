package it.polimi.ingsw.shared.match.view;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.character.Inventor;
import it.polimi.ingsw.game.model.cards.character.Shaman;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builds {@link CardView} snapshots from server-side {@link Card}
 * instances. The view carries the kind, era, and any per-kind extras
 * a CLI client may want to render (Hunter has a "meal" flag, Shaman
 * has "stars", Constructor has "discount" and "prestige", Inventor
 * has "icon", Buildings have "cost", events have an event type).
 *
 * <p>Kept server-side only — clients receive the resulting
 * {@code CardView} via the {@code PICKABLE_UPDATED} event payload.
 */
public final class CardViewBuilder {

    private CardViewBuilder() {}

    public static CardView fromCard(Card card) {
        if (card == null) return null;
        String era = card.getEra() == null ? null : card.getEra().name();
        Map<String, String> extras = new LinkedHashMap<>();

        if (card instanceof CharacterCard cc) {
            String name = cc.getCharacterType().name();
            extras.put("playersNumber", String.valueOf(cc.getPlayersNumber()));
            switch (cc) {
                case Hunter h      -> extras.put("meal", String.valueOf(h.hasMeal()));
                case Shaman s      -> extras.put("stars", String.valueOf(s.getStars()));
                case Constructor c -> extras.put("discount",
                        String.valueOf(c.givesDiscountOnBuildingPurchase()));
                case Inventor in -> {
                    if (in.getIcon() != null) extras.put("icon", in.getIcon().name());
                }
                default -> { /* other character types: nothing extra */ }
            }
            // Character cards do not carry top-level food/prestige —
            // their effect is deferred / per-class.
            return new CardView(name, "CHARACTER", era, null, null, extras);
        }

        if (card instanceof BuildingCard bc) {
            String name = bc.getName().name();
            extras.put("cost", String.valueOf(bc.getCost()));
            return new CardView(name, "BUILDING", era, null, null, extras);
        }

        if (card instanceof EventCard ec) {
            String name = ec.getEventCardType().name();
            return new CardView(name, "EVENT", era, null, null, extras);
        }

        // Unknown subtype — fall back to toString, no extras.
        return new CardView(card.toString(), "UNKNOWN", era, null, null, extras);
    }
}
