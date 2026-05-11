package it.polimi.ingsw.shared.transport;

import it.polimi.ingsw.game.utility.ConfigLoader;

/**
 * Heartbeat (PING/PONG) on/off switch. Driven by {@code hb.enabled} in
 * {@code config.properties} (default true). Cached at class-load so a
 * paused-under-debugger JVM stays consistent.
 */
public final class HeartbeatPolicy {

    private static final boolean ENABLED = ConfigLoader.getBoolean("hb.enabled", true);

    private HeartbeatPolicy() {}

    /**
     * @return {@code true} if PING/PONG should be scheduled and timeouts
     *         enforced; {@code false} when {@code hb.enabled=false} in
     *         {@code config.properties}.
     */
    public static boolean isEnabled() {
        return ENABLED;
    }
}
