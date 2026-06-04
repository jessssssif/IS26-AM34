package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.List;

/**
 * Server-to-client lobby notification contract.
 */
public interface LobbyView {

    void notifyRoomList(String recipientNickname, List<RoomSummaryView> rooms);

    void notifyRoomCreated(RoomSummaryView room);

    void notifyRoomUpdated(RoomSummaryView room);

    void notifyRoomClosed(RoomId roomId);

    void notifyRoomJoined(String nickname, RoomId roomId);

    void notifyRoomLeft(String nickname, RoomId roomId);

    void notifyRoomReadyChanged(String nickname, RoomId roomId, boolean ready);

    void notifyRoomStarted(RoomId roomId);

    void notifyConnectionReady(String nickname, RoomId zombieRoomId, boolean previousMatchEnded);

    void notifyLobbyError(String recipientNickname, String message);
}
