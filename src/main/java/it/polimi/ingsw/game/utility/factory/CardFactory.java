package it.polimi.ingsw.game.utility.factory;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.json.JsonLoader;

import java.util.*;

/**
 * Factory class responsible for initialising and constructing game
 * card decks and the player list. Card data is loaded from JSON
 * resources by {@link JsonLoader}: characters, events and buildings
 * each have their own file, and the factory selects the relevant
 * subset (per-era, per-player-count) for a given match.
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
     * Builds the tribal deck: characters + events from JSON, filtered
     * by player count, grouped and shuffled per Era, stacked I→II→III
     * with Final Events (Era X) at the bottom.
     * @param playerCount 2–5
     */
    public List<Card> buildTribalDeck(int playerCount) {
        List<Card> deck = new ArrayList<>();

        try {
            List<CharacterCard> characters = loader.loadCharacters("/cards/characters.json");
            characters.removeIf(c -> !c.isAvailableFor(playerCount));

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
            throw new IllegalStateException("Could not load tribal cards from JSON", e);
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
     * Builds the Building Card deck for the given player count: loads
     * buildings from JSON, picks per-Era quantities from the balance
     * matrix, and returns them ordered Era I → II → III.
     * @param playerCount 2–5
     * @throws IllegalArgumentException playerCount outside 2–5
     * @throws IllegalStateException JSON missing required cards
     */

    public Map<Era, List<BuildingCard>> buildBuildingDecks(int playerCount) {
        int rowIndex = playerCount - 2;
        if (rowIndex < 0 || rowIndex >= BUILDING_CARD_COUNTS.length)
            throw new IllegalArgumentException("number of players is wrong: " + playerCount);

        List<BuildingCard> allBuildings;
        try {
            allBuildings = loader.loadBuildings("/cards/buildings.json");
        } catch (Exception e) {
            throw new IllegalStateException("Could not load building cards from JSON", e);
        }

        Map<Era, List<BuildingCard>> byEra = new EnumMap<>(Era.class);
        for (Era era : Era.values()) byEra.put(era, new ArrayList<>());
        for (BuildingCard b : allBuildings) byEra.get(b.getEra()).add(b);

        Era[] playableEras = {Era.I, Era.II, Era.III};
        int[] counts = BUILDING_CARD_COUNTS[rowIndex];

        Map<Era, List<BuildingCard>> decks = new EnumMap<>(Era.class);
        for (int i = 0; i < playableEras.length; i++) {
            Era era = playableEras[i];
            List<BuildingCard> pool = byEra.get(era);
            Collections.shuffle(pool);
            if (pool.size() < counts[i])
                throw new IllegalStateException("Not enough " + era + " buildings: need "
                        + counts[i] + ", have " + pool.size());
            decks.put(era, new ArrayList<>(pool.subList(0, counts[i])));
        }
        return decks;
    }

    // ── Players ───────────────────────────────────────────────────────────────

    /**
     * Creates the list of players with sequential nicknames and no color
     * assigned yet (color is chosen during the preparation phase via
     * {@link it.polimi.ingsw.game.controller.phases.GameStartController}).* @param playerCount number of players (2–5)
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

    /** Alias for {@link #buildPlayers(int)} with the same semantics. */
    public List<Player> createPlayers(int playerCount) {
        return buildPlayers(playerCount);
    }
}
