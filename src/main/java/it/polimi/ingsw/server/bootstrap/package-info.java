/**
 * Server process entry point: parses launch arguments and wires every
 * server-side component together.
 *
 * <p>{@link it.polimi.ingsw.server.bootstrap.ServerMain} reads
 * {@code --tcp-port}, {@code --rmi-port}, {@code --tcp-only}/{@code --rmi-only},
 * {@code --rmi-host}, and {@code --db-*} arguments (falling back to
 * {@code config.properties} via {@code ConfigLoader}), then constructs the
 * shared {@code ServerConnectionRegistry} and {@code ServerRoomDirectory}
 * ({@link it.polimi.ingsw.server.network}), a
 * {@link it.polimi.ingsw.server.lobby.LobbyControllerImpl} backed by a
 * {@link it.polimi.ingsw.server.lobby.ServerLobbyEventBroadcaster}, the
 * {@link it.polimi.ingsw.server.match.ServerControllerRouter}, and a
 * {@link it.polimi.ingsw.server.db.ResultRepository} &mdash; either
 * {@link it.polimi.ingsw.server.db.SqlResultRepository} or
 * {@link it.polimi.ingsw.server.db.NoOpResultRepository} depending on
 * {@code db.enabled}. Finally it starts the requested
 * {@code ServerTransport}s (TCP and/or RMI) and blocks.
 *
 * <p>{@code java.rmi.server.hostname} is set from the first non-loopback
 * IPv4 address (or {@code --rmi-host} override) before the RMI registry is
 * created, so remote clients receive a usable stub.
 * <h2>Why one explicit composition root</h2>
 * {@code ServerMain} wires every server-side singleton together by hand — no
 * dependency-injection framework, no service locator. Reading
 * {@code ServerMain} top to bottom is the complete dependency graph: which
 * registry, which router, which repository, in what order. The
 * {@code db.enabled} switch between {@code SqlResultRepository} and
 * {@code NoOpResultRepository} is the one place that decision is made; every
 * consumer of {@code ResultRepository} downstream is written against the
 * interface and never knows which implementation it got.
 *
 * @see it.polimi.ingsw.server.network
 * @see it.polimi.ingsw.server.lobby
 * @see it.polimi.ingsw.server.match
 */
package it.polimi.ingsw.server.bootstrap;
