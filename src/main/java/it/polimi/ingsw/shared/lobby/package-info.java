/**
 * Shared lobby contracts and data-transfer objects: the request/response
 * shapes that cross the wire for room creation, joining, and lobby
 * notifications.
 *
 * <p>Service contracts: {@link it.polimi.ingsw.shared.lobby.LobbyController}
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
 * <h2>Why immutable records</h2>
 * The {@code Serializable} bound is required because RMI serialises return
 * values by value, but immutability is a deliberate choice beyond that
 * requirement. A {@code RoomSummaryView} the client receives is a snapshot,
 * not a live reference to server state — there is no setter the UI layer
 * could call by mistake that would silently do nothing (or, worse, mutate a
 * copy the server never sees). The client always replaces its view of the
 * lobby with a fresh DTO rather than editing one in place, which keeps
 * {@link it.polimi.ingsw.client.lobby} a straightforward "apply this new
 * snapshot" consumer.
 *
 * <p><img src="doc-files/shared-lobby.svg" alt="shared.lobby contracts and DTOs" style="width:100%;">
 *
 * @see it.polimi.ingsw.server.lobby
 * @see it.polimi.ingsw.client.lobby
 */
package it.polimi.ingsw.shared.lobby;
