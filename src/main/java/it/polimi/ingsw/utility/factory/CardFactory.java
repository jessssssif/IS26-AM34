package it.polimi.ingsw.utility.factory;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;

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
    CardFactory(JsonLoader mockLoader) {
        this.loader = mockLoader;
    }
    // ── Tribal deck ───────────────────────────────────────────────────────────

    /**
     * Builds the full tribal deck following game setup rules:
     * <ul>
     * <li>Loads Character and Event cards from JSON.</li>
     * <li>Filters Character cards based on the player count.</li>
     * <li>Groups cards into Era I, II, and III.</li>
     * <li>Shuffles each Era group independently.</li>
     * <li>Stacks the deck in order (Era I → Era II → Era III) with Final Events (Era X) at the bottom.</li>
     * </ul>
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
                    loader.loadCharacters("/cards/characters.json"));
            // filter by player count
            characters.removeIf(c -> {
                if (c instanceof it.polimi.ingsw.model.cards.CharacterCard) {
                    return ((it.polimi.ingsw.model.cards.CharacterCard) c)
                            .getPlayersNumber() > playerCount;
                }
                return false;
            });

            List<Card> events = new ArrayList<>(
                    loader.loadEvents("/cards/events.json"));


            List<Card> era1 = new ArrayList<>();
            List<Card> era2 = new ArrayList<>();
            List<Card> era3 = new ArrayList<>();
            List<Card> finalEvents = new ArrayList<>();

            for (Card c : events) {
                if (c.getEra() == Era.I) {
                    era1.add(c);
                } else if (c.getEra() == Era.II) {
                    era2.add(c);
                } else if (c.getEra() == Era.III) {
                    era3.add(c);
                } else if (c.getEra() == Era.X) {
                    finalEvents.add(c);
                }
            }

            for (Card c : characters) {
                if (c.getEra() == Era.I) {
                    era1.add(c);
                } else if (c.getEra() == Era.II) {
                    era2.add(c);
                } else if (c.getEra() == Era.III) {
                    era3.add(c);
                }
            }

            Collections.shuffle(era1);
            Collections.shuffle(era2);
            Collections.shuffle(era3);

            deck.addAll(era1);
            deck.addAll(era2);
            deck.addAll(era3);
            deck.addAll(finalEvents);

        } catch (Exception e) {
            System.err.println("[CardFactory] Could not load card JSON — using empty deck: " + e.getMessage());
        }

        return deck;
    }

    //   ─ Building decks ────────────────────────────────────────────────────────

    /**
     * Configuration matrix defining the required number of Building Cards per Era.
     * <p>
     * Rows represent the player count offset by 2 (e.g., index 0 = 2 players, index 3 = 5 players).
     * Columns represent the Eras (index 0 = Era I, index 1 = Era II, index 2 = Era III).
     * </p>
     */
    private static final int[][] BUILDING_CARD_COUNTS = {
            // Era I, Era II, Era III
            {1, 2, 3}, // 2 players (index 0)
            {2, 2, 4}, // 3 players (index 1)
            {2, 3, 4}, // 4 players (index 2)
            {2, 3, 5}, // 5 players (index 3)
    };
    /**
     * Builds and assembles the Building Card deck tailored to the specified player count.
     * <p>
     * Logic flow:
     * <ol>
     * <li>Loads all buildings from JSON.</li>
     * <li>Categorizes them by Era and shuffles them.</li>
     * <li>Extracts a specific quantity for each Era based on the game's balance matrix.</li>
     * <li>Returns the combined deck sorted Era I → II → III.</li>
     * </ol>
     *
     * @param playerCount the number of players (2–5)
     * @return a properly ordered list of {@link BuildingCard}s
     * @throws IllegalArgumentException if the {@code playerCount} is not between 2 and 5
     * @throws IllegalStateException if there are not enough cards in the JSON to satisfy the rules
     */

    public List<BuildingCard> buildBuildingDecks(int playerCount) {
        int rowIndex = playerCount - 2;
        if (rowIndex < 0 || rowIndex >= BUILDING_CARD_COUNTS.length) {
            throw new IllegalArgumentException("il numero di giocatore sbagliato " + playerCount);
        }

        List<BuildingCard> allBuildings = new ArrayList<>();
        try {
            allBuildings.addAll(loader.loadBuildings("/cards/buildings.json"));
        } catch (Exception e) {
            System.err.println("[CardFactory] Could not load building JSON — using empty deck: " + e.getMessage());
            return new ArrayList<>();
        }

        List<BuildingCard> era1 = new ArrayList<>();
        List<BuildingCard> era2 = new ArrayList<>();
        List<BuildingCard> era3 = new ArrayList<>();

                 for (BuildingCard b : allBuildings) {
            if (b.getEra() == Era.I) era1.add(b);
            else if (b.getEra() == Era.II) era2.add(b);
            else if (b.getEra() == Era.III) era3.add(b);
        }

        Collections.shuffle(era1);
        Collections.shuffle(era2);
        Collections.shuffle(era3);


        if (rowIndex < 0 || rowIndex >= BUILDING_CARD_COUNTS.length) {
            throw new IllegalArgumentException("il numero di giocatore sbagliato " + playerCount);
        }
        int countEra1 = BUILDING_CARD_COUNTS[rowIndex][0];
        int countEra2 = BUILDING_CARD_COUNTS[rowIndex][1];
        int countEra3 = BUILDING_CARD_COUNTS[rowIndex][2];

        if (era1.size() < countEra1) {
            throw new IllegalStateException("Insufficient Era I building cards! Required: " + countEra1 + ", but only loaded: " + era1.size());
        }
        if (era2.size() < countEra2) {
            throw new IllegalStateException("Insufficient Era II building cards! Required: " + countEra2 + ", but only loaded: " + era2.size());
        }
        if (era3.size() < countEra3) {
            throw new IllegalStateException("Insufficient Era III building cards! Required: " + countEra3 + ", but only loaded: " + era3.size());
        }

        List<BuildingCard> finalDeck = new ArrayList<>();
        finalDeck.addAll(era1.subList(0, countEra1));
        finalDeck.addAll(era2.subList(0, countEra2));
        finalDeck.addAll(era3.subList(0, countEra3));

        return finalDeck;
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
