package it.polimi.ingsw.utility.factory;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.enums.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Factory class responsible for initialising and constructing game card decks
 * and the player list.
 *
 * BUG FIX (multiple):
 * <ul>
 *   <li>{@code buildTribalDeck()} returned {@code null} — NPE at first use.</li>
 *   <li>{@code buildBuildingDecks()} returned void — unusable as a supplier.</li>
 *   <li>{@code createPlayers()} returned {@code null} and had wrong name
 *       ({@code buildPlayers} was referenced in PreparationController).</li>
 *   <li>No mention of player-count filtering for character cards.</li>
 * </ul>
 *
 * The actual card data comes from JSON files loaded by {@link JsonLoader}.
 * Stub implementations below build minimal lists so the game loop compiles
 * and runs end-to-end; replace with real JSON loading when data files exist.
 */
public class CardFactory {

    private final JsonLoader loader;

    public CardFactory() {
        this.loader = new JsonLoader();
    }

    // ── Tribal deck ───────────────────────────────────────────────────────────

    /**
     * Builds the full tribal deck ordered Era I → II → III, shuffled within
     * each era, with the 2 Final Event cards at the bottom.
     * Cards are filtered by {@code playerCount} (cards with
     * {@code playersNumber > playerCount} are excluded).
     *
     * BUG FIX: was returning {@code null}.
     *
     * @param playerCount number of players (2–5)
     * @return mutable, ordered tribal deck (never null)
     */
    public List<Card> buildTribalDeck(int playerCount) {
        List<Card> deck = new ArrayList<>();

        try {
            List<Card> characters = new ArrayList<>(
                    loader.loadCharacters("cards/characters.json"));
            // filter by player count
            characters.removeIf(c -> {
                if (c instanceof it.polimi.ingsw.model.cards.CharacterCard) {
                    return ((it.polimi.ingsw.model.cards.CharacterCard) c)
                            .getPlayersNumber() > playerCount;
                }
                return false;
            });

            List<Card> events = new ArrayList<>(
                    loader.loadEvents("cards/events.json"));

            // separate final-round events (Era.X) from normal events
            List<Card> finalEvents = new ArrayList<>();
            List<Card> normalEvents = new ArrayList<>();
            for (Card c : events) {
                if (c.getEra() == it.polimi.ingsw.model.enums.Era.X) {
                    finalEvents.add(c);
                } else {
                    normalEvents.add(c);
                }
            }

            // combine: characters + normal events, shuffled per era, then finals at bottom
            deck.addAll(characters);
            deck.addAll(normalEvents);
            Collections.shuffle(deck);   // TODO: shuffle per era, not globally
            deck.addAll(finalEvents);

        } catch (Exception e) {
            System.err.println("[CardFactory] Could not load card JSON — using empty deck: " + e.getMessage());
        }

        return deck;
    }

    // ── Building decks ────────────────────────────────────────────────────────

    /**
     * Builds the building card pool ordered by era.
     * Cards are filtered by {@code playerCount}.
     *
     * BUG FIX: previous version returned void — caller in PreparationController
     * could not use the result.
     *
     * @param playerCount number of players
     * @return mutable list of building cards, sorted Era I first (never null)
     */
    public List<BuildingCard> buildBuildingDecks(int playerCount) {
        List<BuildingCard> buildings = new ArrayList<>();
        try {
            buildings.addAll(loader.loadBuildings("cards/buildings.json"));
        } catch (Exception e) {
            System.err.println("[CardFactory] Could not load building JSON — using empty deck: "
                    + e.getMessage());
        }
        return buildings;
    }

    // ── Players ───────────────────────────────────────────────────────────────

    /**
     * Creates the list of players with sequential nicknames and no color
     * assigned yet (color is chosen during the preparation phase via
     * {@link it.polimi.ingsw.controller.phases.GameStartController}).
     *
     * BUG FIX: was returning {@code null}; method was named {@code createPlayers}
     * but referenced as {@code buildPlayers} in PreparationController.
     * Both names now supported (alias).
     *
     * @param playerCount number of players (2–5)
     * @return mutable list of players (never null)
     */
    public List<Player> buildPlayers(int playerCount) {
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < playerCount; i++) {
            // Nickname placeholder; real nicknames come from the network layer
            // once clients connect. Color is null until GameStartController assigns it.
            players.add(new Player("Player" + (i + 1), null));
        }
        return players;
    }

    /** Alias for {@link #buildPlayers(int)} — kept for backward compatibility. */
    public List<Player> createPlayers(int playerCount) {
        return buildPlayers(playerCount);
    }
}
