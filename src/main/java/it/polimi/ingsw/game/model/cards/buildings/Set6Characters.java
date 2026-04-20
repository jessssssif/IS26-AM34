package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingName;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Set6Characters building.
 * From the moment this building is acquired, grants {@code food} food each time
 * the player completes a new full set of all 6 different character types.
 * Sets already completed at the time of acquisition do not count.
 *
 */
public class Set6Characters extends BuildingCard {

    /** Food granted each time a new complete set of 6 character types is formed. */
    private final int food;

    /** Counts characters of each type added since this building was acquired. */
    private final Map<CharacterType, Integer> characterCount = new EnumMap<>(CharacterType.class);

    /** How many complete sets have been rewarded so far. */
    private int setsCompleted = 0;

    public Set6Characters(Era era, CardType cardType, BuildingName name, int cost, int food) {
        super(era, cardType, name, cost);
        this.food = food;
        // Initialize all types to 0 so missing types correctly prevent set completion
        for (CharacterType t : CharacterType.values()) {
            characterCount.put(t, 0);
        }
    }

    /**
     * Called once by {@link Player#addBuildingCard} right after this building is added.
     * Pre-populates {@code characterCount} and {@code setsCompleted} with the current
     * state so that pre-existing sets are never rewarded.
     */
    @Override
    public void onBuildingAdded(Player player) {
        for (CharacterCard c : player.getCharacterDeque()) {
            characterCount.merge(c.getCharacterType(), 1, Integer::sum);
        }
        // Calcola quanti set erano già completati al momento dell'acquisizione
        setsCompleted = characterCount.isEmpty() ? 0 : Collections.min(characterCount.values());
    }
    /**
     * Called by {@link Player#addCharacterCard} for every building owned.
     * Awards food whenever the newly added character completes a new full set.
     */
    @Override
    public void onCharacterAdded(Player player, CharacterCard card) {
        //Se il tipo non esiste ancora nella mappa lo inserisce con valore 1
        //Se esiste già somma 1 al valore precedente
        characterCount.merge(card.getCharacterType(), 1, Integer::sum);
        //Trova il valore minimo tra tutti i contatori e confronta con i set completati finora se è maggiore vuol dire che si è completato un nuovo set
        if (Collections.min(characterCount.values()) > setsCompleted) {
            //aggiorno set completati e do il cibo al giocatore
            setsCompleted++;
            player.addFood(food);
        }
    }
    public int getFood() { return food; }
}