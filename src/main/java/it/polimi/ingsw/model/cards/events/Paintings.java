package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.EventCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Paintings (Pitture Rupestri) event card.
 *
 * Resolution rules:
 * <ul>
 *   <li>If a player has {@code [0, artistsThresholdLoss]} Artists → loses {@code ppLoss} PP</li>
 *   <li>If a player has {@code >= artistsThresholdGain} Artists → gains {@code ppPerArtist} per Artist</li>
 *   <li>PaintingBoost building adds extra food per Artist (queried via Player)</li>
 * </ul>
 */
public class Paintings extends EventCard {

    /**
     * Maximum Artist count that still results in a PP loss
     * (e.g. 1 → having 0 or 1 Artists causes a loss).
     */
    private final int artistsThresholdLoss;

    /** PP lost if the player is at or below the loss threshold. */
    private final int ppLoss;

    /**
     * Minimum Artist count required to gain PP per Artist.
     * (e.g. 2 → having ≥ 2 Artists earns ppPerArtist per Artist).
     */
    private final int artistsThresholdGain;

    /** PP gained per Artist if the player meets the gain threshold. */
    private final int ppPerArtist;

    public Paintings(CardType cardType, Era era, boolean pickable, EventCardType eventCardType,
                     int artistsThresholdLoss, int ppLoss,
                     int artistsThresholdGain, int ppPerArtist) {
        super(cardType, era, pickable, eventCardType);
        this.artistsThresholdLoss = artistsThresholdLoss;
        this.ppLoss = ppLoss;
        this.artistsThresholdGain = artistsThresholdGain;
        this.ppPerArtist = ppPerArtist;
    }

    @Override
    public void activateEffect(List<Player> players, DashBoardListener listener) {
        Map<Player, Integer> prestigeChanged = new LinkedHashMap<>();

        for (Player p : players) {
            int artists = p.countCharactersByType(CharacterType.ARTIST);
            int delta = 0;

            if (artists <= artistsThresholdLoss) {
                // too few artists: lose PP
                delta = -ppLoss;
                p.removePrestige(ppLoss);
            } else if (artists >= artistsThresholdGain) {
                // enough artists: gain PP per Artist
                delta = artists * ppPerArtist;
                p.addPrestige(delta);

                // PaintingBoost buildings grant extra food per Artist
                int foodBonus = p.getPaintingFoodBonusFromBuildings();
                if (foodBonus > 0) {
                    p.addFood(foodBonus);
                }
            }

            prestigeChanged.put(p, delta);
        }

        listener.onPaintingsResolved(prestigeChanged);
    }
}
