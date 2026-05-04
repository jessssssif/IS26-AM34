package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;

/**
 * Client-side in-game command contract.
 *
 * <p>The methods are split into two flavours:
 * <ul>
 *   <li><b>By position</b> ({@link #pickCardByPosition},
 *       {@link #pickExtraCardByPosition}): the caller (CLI parser or
 *       JavaFX click handler) only knows "user clicked the third card
 *       in the upper row". The controller resolves the position to a
 *       card name through the local model and validates the range.
 *       <em>This is the path GUI code should prefer.</em></li>
 *   <li><b>By name</b> ({@link #pickCard}, {@link #pickExtraCard}):
 *       lower-level entry point used when the caller has the card
 *       name already (e.g. an integration test bypassing the model).</li>
 * </ul>
 *
 * <p>{@link #placeTotem} validates the {@code letterOrder} against
 * the model's last broadcast tile snapshot before sending — sparing
 * a server round-trip for typos / occupied tiles.
 *
 * <p>All validation throws {@link IllegalArgumentException} with a
 * user-readable message; CLI/GUI layers surface that to the user
 * without knowing the rules.
 */
public interface ClientMatchController {

    void chooseColor(Color color);

    /**
     * Validates that {@code letterOrder} corresponds to a free tile
     * in the last broadcast snapshot before forwarding to the server.
     *
     * @throws IllegalArgumentException if the tile is unknown, occupied,
     *         or no snapshot is available yet
     */
    void placeTotem(int letterOrder);

    /**
     * Resolves a 1-based position into a card name via the local model
     * and forwards the pick to the server.
     *
     * @throws IllegalArgumentException if the position is out of range
     *         for the requested row
     */
    void pickCardByPosition(boolean fromUpperRow, int position);

    /**
     * Forwards a pick by card name. Used by tests and any caller that
     * already holds the name. Validation is left to the server.
     */
    void pickCard(String cardName, boolean fromUpperRow);

    /** Position-based extra pick — see {@link #pickCardByPosition}. */
    void pickExtraCardByPosition(boolean fromUpperRow, int position);

    /**
     * Name-based extra pick — the by-name counterpart of
     * {@link #pickExtraCardByPosition}. Currently unused by the CLI
     * (which always goes through {@code pickExtraCardByPosition}) but
     * exposed for symmetry with {@link #pickCard} and as the entry
     * point of choice for integration tests.
     */
    @SuppressWarnings("unused")
    void pickExtraCard(String cardName);

    void endTurn();

    void skipExtraTurn();
}
