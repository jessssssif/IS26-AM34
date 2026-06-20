package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Ending6Character building.
 * At end of game, grants 6 PP for every complete set of all 6 different character types
 * in the tribe (one of each: Hunter, Shaman, Artist, Constructor, Inventor, Picker),
 * plus the printed {@code basePrestige} on the card (default 0).
 */
public class Ending6Character extends BuildingCard {
    private static final int POINTS_PER_SET = 6;
    /** Counts only characters acquired after this building is acquired. */
    private int lastComputedSets = 0;

    public Ending6Character(Era era, CardType cardType, BuildingCardType name, int cost) {
        super(era, cardType, name, cost);
    }

    public Ending6Character(Era era, CardType cardType, BuildingCardType name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        Map<CharacterType, Integer> counts = new EnumMap<>(CharacterType.class);
        for (CharacterType t : CharacterType.values()) {
            counts.put(t, 0);
        }
        for (CharacterCard c : player.getCharacterDeque()) {
            counts.merge(c.getCharacterType(), 1, Integer::sum);
        }
        lastComputedSets = Collections.min(counts.values());
        return super.calculateEndGamePrestige(player) + lastComputedSets * POINTS_PER_SET;
    }

    public int getLastComputedSets() {
        return lastComputedSets;
    }

    @Override
    protected String getEffectDescription() {
        return "End of game: +6 PP per complete set of all 6 character types in your tribe.";
    }
}
