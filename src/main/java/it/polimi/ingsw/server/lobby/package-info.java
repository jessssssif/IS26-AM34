/**
 * Server-side lobby logic: room creation, joining, leaving, ready
 * tracking, room start, and reconnection orchestration.
 *
 * <p>{@link it.polimi.ingsw.server.lobby.LobbyServiceImpl} is the
 * {@link it.polimi.ingsw.shared.lobby.LobbyService} implementation used by
 * the transport handlers. It mutates the
 * {@code GameRoomContext}s held by {@code ServerRoomDirectory} (room
 * creation/join/leave/ready), and on {@code startRoom} makes the
 * lobby&rarr;in-game transition atomic on the room monitor: it builds the
 * game state via {@code PreparationController}, wires a
 * {@code GameStateController} to a
 * {@link it.polimi.ingsw.server.match.GameEventAccumulator}, and stores the
 * controller in the room directory so subsequent in-game requests can be
 * routed to it. {@code reconnect} re-attaches a returning player to their
 * room (and, if the match is in progress, resumes it).
 *
 * <p>{@link it.polimi.ingsw.server.lobby.LobbyBroadcaster} is the
 * server-side {@link it.polimi.ingsw.shared.lobby.LobbyView}: it pushes
 * lobby lifecycle notifications (room created/updated/closed,
 * joined/left/ready-changed/started, connection-ready) to clients through
 * {@code ServerConnectionRegistry}, scoped so each event reaches only the
 * target room and the global lobby — never clients sitting in unrelated
 * rooms.
 *
 * <p>Contracts and DTOs (request/response shapes, room state enums) live in
 * {@link it.polimi.ingsw.shared.lobby}; this package contains only the
 * runtime logic that implements those contracts.
 *
 * @see it.polimi.ingsw.shared.lobby
 * @see it.polimi.ingsw.server.network.ServerRoomDirectory
 */
package it.polimi.ingsw.server.lobby;
