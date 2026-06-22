/**
 * Cross-cutting server-side infrastructure: the connection registry, the
 * room directory, per-room runtime state, and connection-lifecycle
 * (heartbeat / disconnect) handling. No handler-specific socket or RMI
 * binding code lives here — that stays in {@link it.polimi.ingsw.server.transport}.
 *
 * <p>{@link it.polimi.ingsw.server.network.ServerConnectionRegistry} is the
 * single source of truth for "who is connected and where". It maps
 * {@link it.polimi.ingsw.shared.protocol.ConnectionId} to a nickname, an
 * optional {@link it.polimi.ingsw.shared.protocol.RoomId} binding, and a
 * {@link it.polimi.ingsw.shared.protocol.ClientEventSink} used to push
 * events back to that connection. Every mutator and lookup normalises its
 * nickname/roomId arguments through
 * {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer} and runs under
 * coarse {@code synchronized(this)} locking — appropriate at this scale
 * because contention is dominated by network I/O latency, not by the size
 * of the locked region. It exposes the scoped lookups
 * {@code getSink(ConnectionId)} (unicast to one connection),
 * {@code getSinkInRoom(nickname, roomId)} (unicast to one player inside one
 * room — globally unique by construction), and
 * {@code getRoomSinks}/{@code getLobbyAndRoomSinks} for broadcasts.
 *
 * <p>{@link it.polimi.ingsw.server.network.ServerRoomDirectory} and
 * {@link it.polimi.ingsw.server.network.GameRoomContext} together model
 * "which rooms exist and what state are they in": the directory is a
 * thread-safe map from {@code RoomId} to {@code GameRoomContext} (lobby
 * state: target players, ready flags, host) and, once a room transitions
 * in-game, to the {@code GameStateController} that owns its domain state.
 *
 * <p>{@link it.polimi.ingsw.server.network.ConnectionLifecycleHandler}
 * implements the FA4 resilience behaviour: both transports invoke
 * {@code onConnectionLost(connectionId)} BEFORE removing the dying
 * connection from the registry (TCP via {@code TcpClientSession}'s close
 * hook, RMI via {@link it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager}
 * timeout). Pre-game, a lost connection is routed through
 * {@code LobbyController.leaveRoom} (re-promoting the host if needed); in-game,
 * the player is marked offline via {@code markDisconnected}, the match is
 * suspended if only one player remains (with a configurable timeout after
 * which the survivor wins), and a later {@code onPlayerReconnected} call
 * resumes the match and re-sends any pending prompt. The handler is
 * idempotent and never throws, since disconnects happen when there is
 * nobody on the wire to receive an error.
 * <h2>Why "before removing from the registry"</h2>
 * {@code onConnectionLost} runs while the dying connection's registry entry
 * still exists, deliberately: the handler needs to read the nickname and room
 * binding to decide what to do (re-promote a host, mark a player offline,
 * check whether anyone is left), and those lookups go through the same
 * {@code ServerConnectionRegistry} the rest of the server uses. Removing the
 * entry first would force the handler to carry its own copy of that state
 * just for this one call. Because the handler is idempotent and never throws,
 * it is safe for both transports to call it from their own close/timeout
 * paths without coordinating with each other.
 *
 * <p><img src="doc-files/registry.svg" alt="server.network connection infrastructure" style="width:100%;">
 *
 * @see it.polimi.ingsw.shared.protocol
 * @see it.polimi.ingsw.server.middleware
 */
package it.polimi.ingsw.server.network;
