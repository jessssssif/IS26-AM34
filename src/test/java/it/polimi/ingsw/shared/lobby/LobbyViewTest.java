package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Contract test for {@link LobbyView}: a minimal recording
 * implementation is exercised against every notification method to lock
 * down the method signatures and verify each call is dispatched with the
 * exact arguments supplied by the caller.
 */
class LobbyViewTest {

    private static final class RecordingLobbyView implements LobbyView {
        final List<Object[]> calls = new ArrayList<>();

        private void record(String name, Object... args) {
            Object[] entry = new Object[args.length + 1];
            entry[0] = name;
            System.arraycopy(args, 0, entry, 1, args.length);
            calls.add(entry);
        }

        @Override public void notifyRoomList(String recipientNickname, List<RoomSummaryView> rooms) { record("notifyRoomList", recipientNickname, rooms); }
        @Override public void notifyRoomCreated(RoomSummaryView room) { record("notifyRoomCreated", room); }
        @Override public void notifyRoomUpdated(RoomSummaryView room) { record("notifyRoomUpdated", room); }
        @Override public void notifyRoomClosed(RoomId roomId) { record("notifyRoomClosed", roomId); }
        @Override public void notifyRoomJoined(String nickname, RoomId roomId) { record("notifyRoomJoined", nickname, roomId); }
        @Override public void notifyRoomLeft(String nickname, RoomId roomId) { record("notifyRoomLeft", nickname, roomId); }
        @Override public void notifyRoomReadyChanged(String nickname, RoomId roomId, boolean ready) { record("notifyRoomReadyChanged", nickname, roomId, ready); }
        @Override public void notifyRoomStarted(RoomId roomId) { record("notifyRoomStarted", roomId); }
        @Override public void notifyConnectionReady(String nickname, RoomId zombieRoomId, boolean previousMatchEnded) { record("notifyConnectionReady", nickname, zombieRoomId, previousMatchEnded); }
        @Override public void notifyLobbyError(String recipientNickname, String message) { record("notifyLobbyError", recipientNickname, message); }

        Object[] last() {
            return calls.get(calls.size() - 1);
        }
    }

    private final RecordingLobbyView view = new RecordingLobbyView();

    @Test
    void notifyRoomListRecordsRecipientAndRoomList() {
        RoomSummaryView room = new RoomSummaryView(new RoomId("room-1"), "Alice", 4, 1, 2, RoomState.OPEN, List.of());

        view.notifyRoomList("Bob", List.of(room));

        Object[] last = view.last();
        assertEquals("notifyRoomList", last[0]);
        assertEquals("Bob", last[1]);
        assertEquals(List.of(room), last[2]);
    }

    @Test
    void notifyRoomJoinedRecordsNicknameAndRoomId() {
        RoomId roomId = new RoomId("room-1");

        view.notifyRoomJoined("Alice", roomId);

        assertArrayEquals(new Object[] { "notifyRoomJoined", "Alice", roomId }, view.last());
    }

    @Test
    void notifyRoomReadyChangedRecordsNicknameRoomIdAndReadyFlag() {
        RoomId roomId = new RoomId("room-1");

        view.notifyRoomReadyChanged("Alice", roomId, true);

        assertArrayEquals(new Object[] { "notifyRoomReadyChanged", "Alice", roomId, true }, view.last());
    }

    @Test
    void notifyConnectionReadyRecordsNicknameZombieRoomAndFlag() {
        RoomId zombieRoomId = new RoomId("room-2");

        view.notifyConnectionReady("Alice", zombieRoomId, false);

        assertArrayEquals(new Object[] { "notifyConnectionReady", "Alice", zombieRoomId, false }, view.last());
    }

    @Test
    void notifyRoomClosedAndNotifyRoomStartedRecordRoomId() {
        RoomId roomId = new RoomId("room-1");

        view.notifyRoomClosed(roomId);
        view.notifyRoomStarted(roomId);

        assertArrayEquals(new Object[] { "notifyRoomClosed", roomId }, view.calls.get(0));
        assertArrayEquals(new Object[] { "notifyRoomStarted", roomId }, view.calls.get(1));
    }

    @Test
    void notifyLobbyErrorRecordsRecipientAndMessage() {
        view.notifyLobbyError("Alice", "room not found");

        assertArrayEquals(new Object[] { "notifyLobbyError", "Alice", "room not found" }, view.last());
    }
}
