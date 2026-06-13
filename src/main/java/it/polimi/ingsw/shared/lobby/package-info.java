/**
 * Shared lobby contracts and data-transfer objects: the request/response
 * shapes that cross the wire for room creation, joining, and lobby
 * notifications.
 *
 * <p>Service contracts: {@link it.polimi.ingsw.shared.lobby.LobbyService}
 * (client&rarr;server room-lifecycle requests — create/join/leave/ready/start/
 * reconnect/list) and {@link it.polimi.ingsw.shared.lobby.LobbyView}
 * (server&rarr;client lobby notifications). {@link it.polimi.ingsw.server.lobby}
 * implements both; {@link it.polimi.ingsw.client.lobby} consumes them.
 *
 * <p>Request DTOs: {@link it.polimi.ingsw.shared.lobby.CreateRoomRequest}
 * and {@link it.polimi.ingsw.shared.lobby.JoinRoomRequest}.
 *
 * <p>View DTOs: {@link it.polimi.ingsw.shared.lobby.RoomSummaryView}
 * (full room snapshot — id, owner, target/connected player counts, state,
 * and the list of {@link it.polimi.ingsw.shared.lobby.RoomPlayerView}
 * members with their host/ready flags) and
 * {@link it.polimi.ingsw.shared.lobby.RoomState} (the
 * {@code OPEN}/{@code IN_GAME}/{@code CLOSED} room lifecycle enum).
 *
 * <p>All records implement {@link java.io.Serializable} for RMI transport
 * and are immutable, matching the read-only "view" pattern used by
 * {@link it.polimi.ingsw.shared.match.view}.
 *
 * @see it.polimi.ingsw.server.lobby
 * @see it.polimi.ingsw.client.lobby
 */
package it.polimi.ingsw.shared.lobby;
