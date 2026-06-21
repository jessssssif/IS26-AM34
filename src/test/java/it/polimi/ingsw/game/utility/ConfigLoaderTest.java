package it.polimi.ingsw.game.utility;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class ConfigLoaderTest {
    @Test
    public void testConfigLoader() {
        // Test existing keys or default values
        assertEquals(4, ConfigLoader.getInt("default.upper.row", 4));
        assertEquals(1, ConfigLoader.getInt("default.lower.row", 1));
        assertEquals("default", ConfigLoader.getString("non.existent", "default"));
    }

    @Test
    public void testConstructor() {
        assertNotNull(new ConfigLoader());
    }
}
