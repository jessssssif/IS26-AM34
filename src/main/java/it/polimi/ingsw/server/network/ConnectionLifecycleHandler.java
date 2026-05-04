package it.polimi.ingsw.server.network;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.Objects;
import java.util.Optional;

/**
 * Single point that reacts to a connection going away (TCP socket
 * closed, RMI heartbeat timeout) and propagates the loss to the right
 * server-side actor:
 * <ul>
 *   <li>If the connection was sitting in a pre-game lobby room,
 *       delegate to {@link LobbyService#leaveRoom} so that
 *       {@code GameRoomContext.detachPlayer} runs (which already
 *       handles host re-promotion when the owner is the one leaving
 *       and there are other players left).</li>
 *   <li>If the connection was in a room whose game already started,
 *       call {@code handleTurnEnd} on the matching
 *       {@link GameStateController} so the game does not stall
 *       waiting for a player who will never play again.</li>
 * </ul>
 *
 * <p>The handler is idempotent: calling it twice for the same
 * {@code ConnectionId} after the registry entry has been removed is a
 * no-op. It is also resilient: it never throws — any failure is
 * swallowed with a {@code System.err} message, because by definition
 * the caller is a transport hook running in a context where there is
 * no client left to report errors to.
 *
 * <p>Transports MUST call {@link #onConnectionLost(ConnectionId)}
 * BEFORE removing the entry from the registry, otherwise the lookup
 * to find the affected nickname/room cannot succeed.
 */
public final class ConnectionLifecycleHandler {

    private final ServerConnectionRegistry connectionRegistry;
    private final ServerRoomDirectory roomDirectory;
    private final LobbyService lobbyService;

    public ConnectionLifecycleHandler(
            ServerConnectionRegistry connectionRegistry,
            ServerRoomDirectory roomDirectory,
            LobbyService lobbyService
    ) {
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry, "connectionRegistry");
        this.roomDirectory = Objects.requireNonNull(roomDirectory, "roomDirectory");
        this.lobbyService = Objects.requireNonNull(lobbyService, "lobbyService");
    }

    /**
     * Called BEFORE the connection is removed from the registry.
     * Looks up nickname and current room, then either ejects the
     * player from the pre-game lobby (re-promoting host if needed) or
     * forces a turn-end on the active game controller.
     */
    public void onConnectionLost(ConnectionId connectionId) {
        if (connectionId == null) return;

        Optional<String> nicknameOpt = connectionRegistry.getNickname(connectionId);
        Optional<RoomId> roomOpt = connectionRegistry.getRoomOf(connectionId);

        if (nicknameOpt.isEmpty() || roomOpt.isEmpty()) {
            // Connection was not in a room (e.g. died right after register
            // before any joinRoom). Nothing to propagate.
            return;
        }

        String nickname = nicknameOpt.get();
        RoomId roomId = roomOpt.get();

        // Pre-game vs in-game decision: ask the room directory.
        Optional<GameStateController> activeController = roomDirectory.getController(roomId);

        try {
            if (activeController.isPresent()) {
                // Game already running: skip the player's turn so the
                // game does not stall. Per project policy: continue the
                // match, the player simply won't play again.
                activeController.get().handleTurnEnd(nickname);
            } else {
                // Pre-game: standard leave-room path. Re-promotion of
                // the host (if this player was the owner) is handled
                // inside GameRoomContext.detachPlayer.
                lobbyService.leaveRoom(nickname, roomId);
            }
        } catch (RuntimeException ex) {
            System.err.println("[disconnect] Failed to propagate disconnect of "
                    + nickname + " in room " + roomId.value()
                    + ": " + ex.getMessage());
        }
    }
}
