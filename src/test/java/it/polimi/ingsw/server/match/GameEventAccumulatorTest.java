package it.polimi.ingsw.server.match;

import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Tests for {@link GameEventAccumulator}: verifies the routing rules applied
 * by {@code sendAllEvents} (per-player, per-room, broadcast, forced-room
 * scope), the defensive defaults for malformed/blank fields, and the
 * "clear after flush" / "no-op when empty" buffer behaviour.
 */
class GameEventAccumulatorTest {

    @Test
    void constructorRejectsNullBroadcaster() {
        assertThrows(NullPointerException.class,
                () -> new GameEventAccumulator(null, new RoomId("room-1")));
    }

    @Test
    void sendAllEventsIsNoOpWhenNoEventWasAccumulated() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, new RoomId("room-1"));

        accumulator.sendAllEvents();

        verifyNoInteractions(broadcaster);
    }

    @Test
    void eventWithRecipientIsSentToThatPlayer() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        RoomId roomId = new RoomId("room-1");
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, roomId);

        accumulator.addEvent("event", "COLOR_ASSIGNED");
        accumulator.addEvent("recipient", "alice");
        accumulator.addEvent("color", "BLUE");
        accumulator.sendAllEvents();

        verify(broadcaster).sendTo(eq("alice"), any(NetworkResponse.class));
        verify(broadcaster, never()).broadcast(any());
        verify(broadcaster, never()).sendToRoom(any(), any());
    }

    @Test
    void eventWithoutRecipientOrRoomIsBroadcastServerWide() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, null);

        accumulator.addEvent("event", "SOME_EVENT");
        accumulator.sendAllEvents();

        verify(broadcaster).broadcast(any(NetworkResponse.class));
        verify(broadcaster, never()).sendTo(any(), any());
        verify(broadcaster, never()).sendToRoom(any(), any());
    }

    @Test
    void eventWithRoomIdAndNoRecipientIsSentToRoom() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        RoomId roomId = new RoomId("room-1");
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, roomId);

        accumulator.addEvent("event", "GAME_STARTED");
        accumulator.sendAllEvents();

        verify(broadcaster).sendToRoom(eq(roomId), any(NetworkResponse.class));
        verify(broadcaster, never()).broadcast(any());
        verify(broadcaster, never()).sendTo(any(), any());
    }

    @Test
    void explicitRoomIdFieldOverridesConstructorRoomId() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        RoomId constructorRoom = new RoomId("room-ctor");
        RoomId explicitRoom = new RoomId("room-explicit");
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, constructorRoom);

        accumulator.addEvent("event", "GAME_STARTED");
        accumulator.addEvent("roomId", explicitRoom.value());
        accumulator.sendAllEvents();

        verify(broadcaster).sendToRoom(eq(explicitRoom), any(NetworkResponse.class));
        verify(broadcaster, never()).sendToRoom(eq(constructorRoom), any());
    }

    @Test
    void forceRoomScopeSendsToRoomEvenWithRecipientSet() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        RoomId roomId = new RoomId("room-1");
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, roomId);

        accumulator.addEvent("event", "PLACE_YOUR_TOTEM");
        accumulator.addEvent("recipient", "alice");
        accumulator.addEvent("scope", "ROOM");
        accumulator.sendAllEvents();

        verify(broadcaster).sendToRoom(eq(roomId), any(NetworkResponse.class));
        verify(broadcaster, never()).sendTo(any(), any());
        verify(broadcaster, never()).broadcast(any());
    }

    @Test
    void forceRoomScopeWithoutRoomIdFallsBackToRecipient() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, null);

        accumulator.addEvent("event", "PLACE_YOUR_TOTEM");
        accumulator.addEvent("recipient", "alice");
        accumulator.addEvent("scope", "ROOM");
        accumulator.sendAllEvents();

        // No roomId is available (constructor and explicit field both null),
        // so the forced-room branch is skipped and the recipient branch wins.
        verify(broadcaster).sendTo(eq("alice"), any(NetworkResponse.class));
        verify(broadcaster, never()).sendToRoom(any(), any());
        verify(broadcaster, never()).broadcast(any());
    }

    @Test
    void payloadExcludesEventRecipientRoomIdAndScopeButKeepsOtherKeys() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        RoomId roomId = new RoomId("room-1");
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, roomId);

        accumulator.addEvent("event", "COLOR_ASSIGNED");
        accumulator.addEvent("recipient", "alice");
        accumulator.addEvent("roomId", "room-1");
        accumulator.addEvent("scope", "ROOM");
        accumulator.addEvent("color", "BLUE");

        java.util.concurrent.atomic.AtomicReference<NetworkResponse> captured = new java.util.concurrent.atomic.AtomicReference<>();
        org.mockito.Mockito.doAnswer(invocation -> {
            captured.set(invocation.getArgument(1));
            return null;
        }).when(broadcaster).sendToRoom(any(), any());

        accumulator.sendAllEvents();

        NetworkResponse event = captured.get();
        assertNotNull(event);
        Map<String, Object> payload = event.payload();
        assertFalse(payload.containsKey("event"));
        assertFalse(payload.containsKey("recipient"));
        assertFalse(payload.containsKey("roomId"));
        assertFalse(payload.containsKey("scope"));
        assertEquals("BLUE", payload.get("color"));
        assertEquals("COLOR_ASSIGNED", event.eventType());
        assertEquals("alice", event.recipientNickname());
    }

    @Test
    void missingEventTypeDefaultsToUnknownEvent() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, null);

        // No "event" key at all, but the map is non-empty so sendAllEvents proceeds.
        accumulator.addEvent("foo", "bar");

        java.util.concurrent.atomic.AtomicReference<NetworkResponse> captured = new java.util.concurrent.atomic.AtomicReference<>();
        org.mockito.Mockito.doAnswer(invocation -> {
            captured.set(invocation.getArgument(0));
            return null;
        }).when(broadcaster).broadcast(any());

        accumulator.sendAllEvents();

        assertEquals("UNKNOWN_EVENT", captured.get().eventType());
    }

    @Test
    void blankEventTypeDefaultsToUnknownEvent() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, null);

        accumulator.addEvent("event", "   ");

        java.util.concurrent.atomic.AtomicReference<NetworkResponse> captured = new java.util.concurrent.atomic.AtomicReference<>();
        org.mockito.Mockito.doAnswer(invocation -> {
            captured.set(invocation.getArgument(0));
            return null;
        }).when(broadcaster).broadcast(any());

        accumulator.sendAllEvents();

        assertEquals("UNKNOWN_EVENT", captured.get().eventType());
    }

    @Test
    void blankRecipientIsTreatedAsAbsent() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        RoomId roomId = new RoomId("room-1");
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, roomId);

        accumulator.addEvent("event", "GAME_STARTED");
        accumulator.addEvent("recipient", "  ");

        java.util.concurrent.atomic.AtomicReference<NetworkResponse> captured = new java.util.concurrent.atomic.AtomicReference<>();
        org.mockito.Mockito.doAnswer(invocation -> {
            captured.set(invocation.getArgument(1));
            return null;
        }).when(broadcaster).sendToRoom(any(), any());

        accumulator.sendAllEvents();

        assertNull(captured.get().recipientNickname());
        verify(broadcaster, never()).sendTo(any(), any());
    }

    @Test
    void clearDiscardsAccumulatedEventWithoutSending() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, new RoomId("room-1"));

        accumulator.addEvent("event", "SOME_EVENT");
        accumulator.clear();
        accumulator.sendAllEvents();

        verifyNoInteractions(broadcaster);
    }

    @Test
    void bufferIsClearedAfterSendAllowingFreshAccumulation() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        RoomId roomId = new RoomId("room-1");
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, roomId);

        accumulator.addEvent("event", "FIRST_EVENT");
        accumulator.sendAllEvents();

        // Second flush with nothing accumulated must be a no-op.
        accumulator.sendAllEvents();

        verify(broadcaster, org.mockito.Mockito.times(1)).sendToRoom(eq(roomId), any());
    }

    @Test
    void setRoomIdChangesTargetForSubsequentRoomScopedEvents() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        RoomId initialRoom = new RoomId("room-initial");
        RoomId newRoom = new RoomId("room-new");
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, initialRoom);

        accumulator.setRoomId(newRoom);
        accumulator.addEvent("event", "GAME_STARTED");
        accumulator.sendAllEvents();

        verify(broadcaster).sendToRoom(eq(newRoom), any(NetworkResponse.class));
    }

    @Test
    void forceRoomScopeStillExposesRecipientAsEventSubject() {
        ServerMatchEventBroadcaster broadcaster = mock(ServerMatchEventBroadcaster.class);
        RoomId roomId = new RoomId("room-1");
        GameEventAccumulator accumulator = new GameEventAccumulator(broadcaster, roomId);

        accumulator.addEvent("event", "PLACE_YOUR_TOTEM");
        accumulator.addEvent("recipient", "alice");
        accumulator.addEvent("scope", "ROOM");

        java.util.concurrent.atomic.AtomicReference<NetworkResponse> captured = new java.util.concurrent.atomic.AtomicReference<>();
        org.mockito.Mockito.doAnswer(invocation -> {
            captured.set(invocation.getArgument(1));
            return null;
        }).when(broadcaster).sendToRoom(any(), any());

        accumulator.sendAllEvents();

        assertEquals("alice", captured.get().recipientNickname());
        assertTrue(captured.get().payload().isEmpty() || !captured.get().payload().containsKey("recipient"));
    }
}
