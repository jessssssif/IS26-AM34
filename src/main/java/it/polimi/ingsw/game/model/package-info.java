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
 * @see it.polimi.ingsw.game.model.dashboard
 * @see it.polimi.ingsw.game.model.cards
 * @see it.polimi.ingsw.game.model.listener
 */
package it.polimi.ingsw.game.model;
