package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyEventApplier;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.lobby.DefaultClientLobbyController;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.DefaultClientMatchController;
import it.polimi.ingsw.client.middleware.VirtualServerImpl;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.client.transport.ClientEventRouter;
import it.polimi.ingsw.client.transport.rmi.RmiClientTransport;
import it.polimi.ingsw.client.transport.tcp.TcpClientTransport;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.VirtualServer;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ClientMain}, the CLI client bootstrap.
 *
 * <p>{@code main(String[])} itself is NOT exercised here: it reads
 * interactive input from {@code System.in} via {@link it.polimi.ingsw.client.view.CliClientView},
 * opens a real {@link VirtualServer} (TCP socket or RMI export) and, in
 * the re-entrant session loop, blocks on a read-line loop until the
 * stream is exhausted. None of that is meaningfully unit-testable
 * without a live server and a controlled stdin.
 *
 * <p>What IS covered:
 * <ul>
 *   <li>The package-public factory methods ({@code createVirtualServer},
 *       {@code createGameModel}, {@code createLobbyModel},
 *       {@code createGameAdapter}, {@code createLobbyAdapter},
 *       {@code createDispatcher}, {@code createLobbyController},
 *       {@code createGameController}) — these are the "wiring decision"
 *       seams the bootstrap uses to build the Observer graph, and the
 *       class Javadoc explicitly says they are "kept package-public so
 *       tests can substitute".</li>
 *   <li>{@code createVirtualServer} picks {@link TcpClientTransport} for
 *       {@link TransportType#TCP} and {@link RmiClientTransport} for
 *       {@link TransportType#RMI} (transport selection is the main
 *       "factory decision" in this class).</li>
 *   <li>{@code detectCallbackAddress(String)}, a private static helper
 *       with no side effects, invoked via reflection: it must always
 *       return a non-blank hostname/IP, never throw, even when given an
 *       unresolvable host (it has a chain of fallbacks ending in
 *       {@code "localhost"}).</li>
 *   <li>The {@code JOIN_ACK_WAIT_MS} / {@code CONNECTION_READY_WAIT_MS}
 *       config-driven constants resolve to positive values (sanity check
 *       on the {@code ConfigLoader} wiring, read via reflection since the
 *       fields are private).</li>
 * </ul>
 */
class ClientMainTest {

    // ── createVirtualServer: transport selection ──────────────────────────

    @Test
    void createVirtualServerWithTcpReturnsVirtualServerImplWrappingTcpTransport() throws Exception {
        VirtualServer proxy = ClientMain.createVirtualServer(TransportType.TCP);

        assertInstanceOf(VirtualServerImpl.class, proxy);
        assertInstanceOf(TcpClientTransport.class, transportOf(proxy));
    }

    @Test
    void createVirtualServerWithRmiReturnsVirtualServerImplWrappingRmiTransport() throws Exception {
        VirtualServer proxy = ClientMain.createVirtualServer(TransportType.RMI);
        try {
            assertInstanceOf(VirtualServerImpl.class, proxy);
            assertInstanceOf(RmiClientTransport.class, transportOf(proxy));
        } finally {
            // Best-effort cleanup of the RMI export created by the constructor.
            proxy.disconnect();
        }
    }

    // ── createGameModel / createLobbyModel ───────────────────────────────

    @Test
    void createGameModelBuildsClientMatchModelWithNormalisedNickname() {
        ClientMatchModel model = ClientMain.createGameModel("Alice");

        assertEquals("alice", model.getNickname(), "nickname must be normalised (lower-case)");
    }

    @Test
    void createLobbyModelBuildsClientLobbyModelForGivenNickname() {
        ClientLobbyModel model = ClientMain.createLobbyModel("Bob");

        assertNotNull(model);
        // ClientLobbyModel does not expose a getter for nickname directly in
        // every variant, but construction must not throw and must yield a
        // usable, freshly-created model with no current room.
        assertNull(model.getCurrentRoom());
    }

    // ── createGameAdapter / createLobbyAdapter / createDispatcher ────────

    @Test
    void createGameAdapterWrapsModelAndInfoListener() {
        ClientMatchModel model = ClientMain.createGameModel("alice");
        InfoListener info = noOpInfoListener();

        ClientMatchEventApplier adapter = ClientMain.createGameAdapter(model, info);

        assertNotNull(adapter);
    }

    @Test
    void createLobbyAdapterWrapsLobbyAndMatchModels() {
        ClientLobbyModel lobbyModel = ClientMain.createLobbyModel("alice");
        ClientMatchModel matchModel = ClientMain.createGameModel("alice");
        InfoListener info = noOpInfoListener();

        ClientLobbyEventApplier adapter = ClientMain.createLobbyAdapter(lobbyModel, matchModel, info);

        assertNotNull(adapter);
    }

    @Test
    void createDispatcherBuildsRouterFromBothAdapters() {
        ClientLobbyModel lobbyModel = ClientMain.createLobbyModel("alice");
        ClientMatchModel matchModel = ClientMain.createGameModel("alice");
        InfoListener info = noOpInfoListener();
        ClientMatchEventApplier gameAdapter = ClientMain.createGameAdapter(matchModel, info);
        ClientLobbyEventApplier lobbyAdapter = ClientMain.createLobbyAdapter(lobbyModel, matchModel, info);

        ClientEventRouter dispatcher = ClientMain.createDispatcher(gameAdapter, lobbyAdapter);

        assertNotNull(dispatcher);
    }

    // ── createLobbyController / createGameController ────────────────────

    @Test
    void createLobbyControllerReturnsDefaultClientLobbyController() {
        VirtualServer proxy = ClientMain.createVirtualServer(TransportType.TCP);
        ClientLobbyModel lobbyModel = ClientMain.createLobbyModel("alice");

        ClientLobbyController controller = ClientMain.createLobbyController(proxy, lobbyModel);

        assertInstanceOf(DefaultClientLobbyController.class, controller);
    }

    @Test
    void createGameControllerReturnsDefaultClientMatchControllerBoundToRoomId() {
        VirtualServer proxy = ClientMain.createVirtualServer(TransportType.TCP);
        ClientMatchModel matchModel = ClientMain.createGameModel("alice");
        RoomId roomId = new RoomId("room-1");

        ClientMatchController controller = ClientMain.createGameController(proxy, matchModel, roomId);

        assertInstanceOf(DefaultClientMatchController.class, controller);
    }

    // ── detectCallbackAddress (private static helper) ────────────────────

    @Test
    void detectCallbackAddressForLocalhostReturnsNonBlankAddress() throws Exception {
        String address = invokeDetectCallbackAddress("localhost");

        assertNotNull(address);
        assertFalse(address.isBlank(), "callback address must not be blank");
    }

    @Test
    void detectCallbackAddressForUnresolvableHostFallsBackWithoutThrowing() throws Exception {
        // "invalid.invalid" is a reserved, guaranteed-unresolvable TLD (RFC 2606-ish
        // convention used widely in test suites). The method must not throw and
        // must fall back through its interface-walk / localhost chain.
        String address = invokeDetectCallbackAddress("invalid.invalid.invalid");

        assertNotNull(address);
        assertFalse(address.isBlank(), "fallback address must not be blank even for an unresolvable host");
    }

    // ── Config-driven wait constants ──────────────────────────────────────

    @Test
    void joinAckWaitMsIsPositive() throws Exception {
        long value = (long) staticField("JOIN_ACK_WAIT_MS");
        assertTrue(value > 0, "JOIN_ACK_WAIT_MS must be a positive duration");
    }

    @Test
    void connectionReadyWaitMsIsPositive() throws Exception {
        long value = (long) staticField("CONNECTION_READY_WAIT_MS");
        assertTrue(value > 0, "CONNECTION_READY_WAIT_MS must be a positive duration");
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private static InfoListener noOpInfoListener() {
        return new InfoListener() {
            @Override public void onInfo(String message) { }
            @Override public void onError(String message) { }
        };
    }

    /** Reads the private {@code transport} field of a {@link VirtualServerImpl}. */
    private static Object transportOf(VirtualServer proxy) throws Exception {
        Field f = VirtualServerImpl.class.getDeclaredField("transport");
        f.setAccessible(true);
        return f.get(proxy);
    }

    private static String invokeDetectCallbackAddress(String host) throws Exception {
        Method m = ClientMain.class.getDeclaredMethod("detectCallbackAddress", String.class);
        m.setAccessible(true);
        return (String) m.invoke(null, host);
    }

    private static Object staticField(String name) throws Exception {
        Field f = ClientMain.class.getDeclaredField(name);
        f.setAccessible(true);
        assertTrue(Modifier.isStatic(f.getModifiers()), name + " must be static");
        return f.get(null);
    }
}
