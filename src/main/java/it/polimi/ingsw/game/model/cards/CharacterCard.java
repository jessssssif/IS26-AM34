package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.InventorIcon;
import it.polimi.ingsw.shared.match.view.CardView;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Base class for all Character cards (Hunters, Shamans, Artists, etc.).
 * Character cards can always be picked at no food cost; their food
 * requirement is deferred to the Sustentance event. The field
 * {@code playersNumber} indicates the minimum player count required
 * for this card to be included in the tribal deck.
 */
public abstract class CharacterCard extends Card {

    private final CharacterType characterType;

    /**
     * Minimum number of players required for this card to be included in the tribal deck.
     */
    private final int playersNumber;

    public CharacterCard(Era era, CardType cardType, CharacterType characterType, int playersNumber) {
        super(era, cardType);
        this.characterType = characterType;
        this.playersNumber = playersNumber;
    }

    @Override
    public boolean isCharacterCard() { return true; }
    /** Character cards are always pickable — no food cost at pick time. */
    @Override
    public boolean isPickable(Player player) {
        return true;
    }
    public boolean isAvailableFor(int playerCount) {
        return this.playersNumber <= playerCount;
    }
    public int getEndGamePrestige(Player player) {
        return 0;
    }
    public InventorIcon getIcon() { return null; }
    public int getStars() { return 0; }
    public boolean isArtist() { return false; }
    public boolean isHunter() { return false; }
    public boolean isConstructor() { return false; }
    public boolean isPicker() { return false; }
    public boolean isShaman()   { return false; }
    public boolean isInventor() { return false; }

    public CharacterType getCharacterType() {
        return characterType;
    }

    public int getPlayersNumber() {
        return playersNumber;
    }

    /**
     * Builds the {@link it.polimi.ingsw.shared.match.view.CardView}
     * shared by all character subtypes. Subclasses contribute their
     * own kind-specific entries through the
     * {@link #addCharacterExtras(java.util.Map)} hook — that's where
     * Hunter adds {@code meal}, Shaman adds {@code stars}, etc.
     * Character cards do not carry top-level food/prestige: their
     * effects are deferred to events / end of game.
     */
    @Override
    public final CardView toCardView() {
        Map<String, String> extras = new LinkedHashMap<>();
        extras.put("playersNumber", String.valueOf(playersNumber));
        addCharacterExtras(extras);
        String era = getEra() == null ? null : getEra().name();
        return new CardView(
                characterType.name(), "CHARACTER", era, null, null, extras);
    }

    /**
     * Hook for character subtypes to contribute kind-specific entries
     * to the {@code extras} map of their {@link
     * it.polimi.ingsw.shared.match.view.CardView}. Default no-op:
     * generic character cards expose only the {@code playersNumber}
     * already added by the base implementation.
     */
    protected void addCharacterExtras(Map<String, String> extras) {
        // generic character: no extra entries
    }

    @Override
    public String toString() { return characterType.name(); }
}
