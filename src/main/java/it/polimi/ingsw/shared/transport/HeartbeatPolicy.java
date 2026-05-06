package it.polimi.ingsw.shared.transport;

import it.polimi.ingsw.game.utility.ConfigLoader;

/**
 * Single decision point for whether the network heartbeat (PING/PONG) is
 * active in this JVM.
 *
 * <p>Driven entirely by the {@code hb.enabled} property in
 * {@code config.properties}:
 * <ul>
 *   <li>{@code hb.enabled=true} (default) — heartbeat scheduled and timeouts
 *       enforced; the configured intervals from {@code hb.ping.ms} and
 *       {@code hb.timeout.ms} apply.</li>
 *   <li>{@code hb.enabled=false} — heartbeat skipped; useful when running
 *       under a debugger so a paused JVM doesn't trip the timeout.</li>
 * </ul>
 *
 * <p>The decision is read once at class-load and cached, so changing the
 * file at runtime requires a JVM restart. This keeps the answer stable
 * for the lifetime of the process and avoids the heartbeat scheduler and
 * the timeout watcher disagreeing about the policy.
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
