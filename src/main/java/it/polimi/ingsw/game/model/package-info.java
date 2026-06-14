/**
 * Top-level domain model for the MESOS board game: the mutable per-player
 * state and the listener contracts used to observe it.
 *
 * <p>{@link it.polimi.ingsw.game.model.Player} holds one player's tribe
 * ({@code characterDeque} and {@code buildingDeque}), resources ({@code food},
 * {@code prestige}), colour and connection state ({@code online}). Every
 * mutation — a card added, food or prestige changed, an end-game building
 * effect computed — is reported to the registered
 * {@link it.polimi.ingsw.game.model.listener.PlayerListener} via
 * {@code addListener}, following the Observer pattern: the model never knows
 * about the network or the view, it only notifies its listener, which in
 * practice is {@link it.polimi.ingsw.game.controller.GameStateController}.
 *
 * <p>The rest of the board state ({@link it.polimi.ingsw.game.model.dashboard.Dashboard},
 * the card hierarchy in {@link it.polimi.ingsw.game.model.cards}, and the
 * domain enums in {@link it.polimi.ingsw.game.model.enums}) lives in the
 * sibling sub-packages; this package is the root of the
 * {@code game.controller} &rarr; {@code game.model} flow, where controllers
 * mutate {@code Player}/{@code Dashboard} state and receive the resulting
 * notifications back through {@link it.polimi.ingsw.game.model.listener}.
 *
 * <h2>Design choices</h2>
 * <ul>
 *   <li><b>Connection state lives in the domain model.</b> {@code online}
 *       defaults to {@code true} and is flipped by
 *       {@link it.polimi.ingsw.game.controller.GameStateController#markDisconnected}/
 *       {@code markReconnected} on disconnect/reconnect. Putting it on
 *       {@code Player} (rather than only in the server's connection
 *       registry) lets the round/turn logic itself decide to skip an offline
 *       player's turn — the phase controllers need no network awareness to
 *       implement that resilience behaviour.</li>
 *   <li><b>Two typed deques instead of one {@code List<Card>}.</b>
 *       {@code characterDeque} and {@code buildingDeque} are kept separate so
 *       that end-game scoring, Inventor-icon counting, Constructor-discount
 *       stacking and similar tribe-wide computations can iterate the
 *       relevant collection directly and call methods specific to
 *       {@code CharacterCard}/{@code BuildingCard} without casting or
 *       filtering by {@code CardType} first.</li>
 * </ul>
 *
 * @see it.polimi.ingsw.game.model.dashboard
 * @see it.polimi.ingsw.game.model.cards
 * @see it.polimi.ingsw.game.model.listener
 */
package it.polimi.ingsw.game.model;
