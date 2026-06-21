package it.polimi.ingsw.client.view.gui.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link GameNotificationService}: the static singleton router
 * that forwards in-game toast notifications to the currently-active
 * {@code GameSceneController} handler.
 *
 * <p>{@code register}/{@code unregister} are package-private, so this test
 * lives in the same {@code it.polimi.ingsw.client.view.gui.controller}
 * package and exercises them directly with a plain recording lambda — no
 * JavaFX toolkit is needed since the service itself holds no UI state, just
 * a {@code BiConsumer} reference.
 *
 * <p>{@code @AfterEach} always calls {@link GameNotificationService#unregister()}
 * so the static handler field doesn't leak a stale consumer into other tests
 * in the same JVM.
 */
class GameNotificationServiceTest {

    private record Notification(String message, boolean isError) {}

    @AfterEach
    void clearHandler() {
        GameNotificationService.unregister();
    }

    @Test
    void postWithoutRegisteredHandlerIsSilentlyDropped() {
        // No register() call: post must not throw even though nothing is listening.
        assertDoesNotThrow(() -> GameNotificationService.post("hello", false));
    }

    @Test
    void postDeliversMessageAndErrorFlagToRegisteredHandler() {
        List<Notification> received = new ArrayList<>();
        GameNotificationService.register((msg, err) -> received.add(new Notification(msg, err)));

        GameNotificationService.post("Card picked", false);
        GameNotificationService.post("Invalid move", true);

        assertEquals(2, received.size());
        assertEquals(new Notification("Card picked", false), received.get(0));
        assertEquals(new Notification("Invalid move", true), received.get(1));
    }

    @Test
    void unregisterStopsFurtherDelivery() {
        List<Notification> received = new ArrayList<>();
        GameNotificationService.register((msg, err) -> received.add(new Notification(msg, err)));

        GameNotificationService.unregister();
        GameNotificationService.post("after unregister", false);

        assertTrue(received.isEmpty(), "messages posted after unregister must be dropped");
    }

    @Test
    void postWithNullOrEmptyMessageDoesNotThrowAndIsForwardedAsIs() {
        List<Notification> received = new ArrayList<>();
        GameNotificationService.register((msg, err) -> received.add(new Notification(msg, err)));

        assertDoesNotThrow(() -> GameNotificationService.post(null, false));
        assertDoesNotThrow(() -> GameNotificationService.post("", true));

        assertEquals(2, received.size());
        assertEquals(new Notification(null, false), received.get(0));
        assertEquals(new Notification("", true), received.get(1));
    }

    @Test
    void rapidRepeatedCallsAreAllDeliveredInOrder() {
        List<Notification> received = new ArrayList<>();
        GameNotificationService.register((msg, err) -> received.add(new Notification(msg, err)));

        for (int i = 0; i < 50; i++) {
            GameNotificationService.post("msg-" + i, i % 2 == 0);
        }

        assertEquals(50, received.size());
        assertEquals("msg-0", received.get(0).message());
        assertEquals("msg-49", received.get(49).message());
        assertTrue(received.get(0).isError());
        assertFalse(received.get(49).isError());
    }

    @Test
    void registeringNewHandlerReplacesThePreviousOne() {
        List<Notification> first = new ArrayList<>();
        List<Notification> second = new ArrayList<>();
        GameNotificationService.register((msg, err) -> first.add(new Notification(msg, err)));
        GameNotificationService.register((msg, err) -> second.add(new Notification(msg, err)));

        GameNotificationService.post("hello", false);

        assertTrue(first.isEmpty(), "the replaced handler must not receive further notifications");
        assertEquals(1, second.size());
    }
}
