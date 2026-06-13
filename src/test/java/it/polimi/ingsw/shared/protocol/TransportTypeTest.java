package it.polimi.ingsw.shared.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Covers {@link TransportType}: the two expected constants and the
 * standard enum {@code valueOf}/{@code values} contract.
 */
class TransportTypeTest {

    @Test
    void valuesContainsExactlyTcpAndRmiInDeclarationOrder() {
        assertArrayEquals(new TransportType[] { TransportType.TCP, TransportType.RMI }, TransportType.values());
    }

    @Test
    void valueOfResolvesEachConstantByName() {
        assertEquals(TransportType.TCP, TransportType.valueOf("TCP"));
        assertEquals(TransportType.RMI, TransportType.valueOf("RMI"));
    }
}
