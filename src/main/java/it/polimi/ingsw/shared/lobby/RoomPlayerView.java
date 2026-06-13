package it.polimi.ingsw.shared.lobby;

import java.io.Serializable;

import java.io.Serial;
/**
 * Lobby-facing snapshot of one room member, one entry in
 * {@link RoomSummaryView#players()}. Carried by every
 * {@code "ROOM_CREATED"}/{@code "ROOM_UPDATED"}/{@code "ROOM_LIST"} event
 * via {@link LobbyView}.
 *
 * @param nickname the member's (normalised) nickname
 * @param host     {@code true} if this member is the room's host (the only
 *                 player allowed to call {@code START_ROOM}); promoted
 *                 automatically to the next member if the current host
 *                 leaves (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1)
 * @param ready    {@code true} if this member has toggled their ready flag
 *                 via {@code MARK_READY}
 */
public record RoomPlayerView(
        String nickname,
        boolean host,
        boolean ready
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

