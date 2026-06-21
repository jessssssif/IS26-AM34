package it.polimi.ingsw.shared.transport;

import it.polimi.ingsw.game.utility.ConfigLoader;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Covers {@link HeartbeatPolicy}: {@link HeartbeatPolicy#isEnabled()}
 * reflects the {@code hb.enabled} flag from {@code config.properties}
 * (cached at class-load), matching the same lookup performed directly
 * through {@link ConfigLoader}.
 */
class HeartbeatPolicyTest {

    @Test
    void isEnabledMatchesConfiguredHbEnabledFlag() {
        boolean configured = ConfigLoader.getBoolean("hb.enabled", true);

        assertEquals(configured, HeartbeatPolicy.isEnabled());
    }

    @Test
    void isEnabledIsTrueByDefaultConfiguration() {
        // src/main/resources/config.properties ships with hb.enabled=true.
        assertTrue(HeartbeatPolicy.isEnabled());
    }
}
