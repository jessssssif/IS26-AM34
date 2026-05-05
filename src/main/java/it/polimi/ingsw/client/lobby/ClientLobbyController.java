package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;

/**
 * Client-side lobby command contract.
 */
public interface ClientLobbyController {

    RoomId createRoom(int targetPlayers);

    void joinRoom(RoomId roomId);

    void leaveRoom(RoomId roomId);

    void setReady(RoomId roomId, boolean ready);

    void startRoom(RoomId roomId);

    void reconnect(RoomId roomId);

    void refreshOpenRooms();
}
