/**
 * Single-jar entry point for the MESOS application.
 *
 * <p>{@link it.polimi.ingsw.App} is the {@code Main-Class}: it reads the
 * first command-line argument ({@code server} or {@code client}) and
 * forwards the rest to {@code ServerMain} or {@code ClientMain}. It holds
 * no other logic — the real structure of the project lives in four
 * top-level packages:
 *
 * <ul>
 *   <li>{@code it.polimi.ingsw.game} — the MESOS board-game domain model
 *       and its phase-based controller (see {@link it.polimi.ingsw.game.controller}
 *       and {@link it.polimi.ingsw.game.model});</li>
 *   <li>{@code it.polimi.ingsw.shared} — wire-protocol and view types shared
 *       between client and server (see {@link it.polimi.ingsw.shared.protocol});</li>
 *   <li>{@code it.polimi.ingsw.server} — the server-side network, lobby and
 *       match infrastructure (see {@link it.polimi.ingsw.server.network});</li>
 *   <li>{@code it.polimi.ingsw.client} — the CLI and GUI clients.</li>
 * </ul>
 *
 * @see it.polimi.ingsw.App
 */
package it.polimi.ingsw;
