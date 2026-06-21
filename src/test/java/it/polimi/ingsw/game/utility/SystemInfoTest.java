package it.polimi.ingsw.game.utility;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class SystemInfoTest {
    @Test
    public void testSystemInfo() {
        assertNotNull(SystemInfo.javaVersion());
        // javafxVersion can be null
        assertDoesNotThrow(SystemInfo::javafxVersion);
    }

    @Test
    public void testConstructor() {
        assertNotNull(new SystemInfo());
    }
}
