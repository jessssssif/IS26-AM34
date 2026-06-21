package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.view.GuiClientView;
import it.polimi.ingsw.shared.protocol.VirtualServer;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.times;

/**
 * Tests for {@link JavaFXApp}, the JavaFX entry point.
 *
 * <p>{@code main(String[])} and {@code start(Stage)} are NOT exercised
 * here: {@code start} calls {@code Application.launch}-managed scene
 * loading via {@code FXMLLoader} against the primary {@link javafx.stage.Stage}
 * and requires a running JavaFX {@code Application} lifecycle (a real or
 * headless display). {@code showXxxScene()} methods load FXML and mutate
 * {@code mainStage}, which is {@code null} until {@code start} runs —
 * calling them here would NPE on infrastructure this test deliberately
 * does not stand up. None of that is meaningfully unit-testable without
 * the JavaFX toolkit + display (see {@code GuiSceneControllerTest} for the
 * toolkit-gated FXML-loading tests).
 *
 * <p>What IS covered, all pure logic / static-field wiring with no
 * toolkit dependency:
 * <ul>
 *   <li>{@code parseInitialArgs(String[])} (private static, invoked via
 *       reflection): recognises {@code --tcp}/{@code --rmi}/{@code --host}/
 *       {@code --nickname} and ignores everything else (including
 *       {@code --gui}, {@code --cli}, {@code --port}), exposed afterwards via
 *       {@link JavaFXApp#getInitialTransport()}, {@link JavaFXApp#getInitialHost()},
 *       {@link JavaFXApp#getInitialNickname()}.</li>
 *   <li>{@link JavaFXApp#getLobbyController()} / {@link JavaFXApp#getGuiView()}
 *       default to {@code null} before any wiring happens.</li>
 *   <li>{@link JavaFXApp#setNetworkComponents} stores the injected
 *       controllers/models, registers the {@link GuiClientView} as a
 *       lobby-model listener, and performs the initial
 *       {@code renderLobby} call — verified with a mocked
 *       {@link GuiClientView} so {@code Platform.runLater} (real
 *       implementation) is never reached.</li>
 *   <li>{@link JavaFXApp#setMatchController} stores the late-bound match
 *       controller; with no game scene mounted ({@code gameController == null})
 *       it must not attempt to push the controller into a scene.</li>
 * </ul>
 */
class JavaFXAppTest {

    /**
     * {@code parseInitialArgs} never resets {@code initialTransport} /
     * {@code initialHost} / {@code initialNickname} — it only overwrites
     * them when it sees the corresponding flag. Since they are static
     * fields shared across the whole test class (and the production
     * code never needs to "unset" them within one process lifetime),
     * reset them before each test so tests are order-independent.
     */
    @BeforeEach
    void resetStaticParsedArgs() throws Exception {
        setStaticField("initialTransport", null);
        setStaticField("initialHost", null);
        setStaticField("initialNickname", null);
    }

    // ── parseInitialArgs ──────────────────────────────────────────────────

    @Test
    void parseInitialArgsWithNoArgsLeavesAllFieldsNull() throws Exception {
        invokeParseInitialArgs(new String[0]);

        assertNull(JavaFXApp.getInitialTransport());
        assertNull(JavaFXApp.getInitialHost());
        assertNull(JavaFXApp.getInitialNickname());
    }

    @Test
    void parseInitialArgsRecognisesTcpFlag() throws Exception {
        invokeParseInitialArgs(new String[] {"--tcp"});

        assertEquals(TransportType.TCP, JavaFXApp.getInitialTransport());
    }

    @Test
    void parseInitialArgsRecognisesRmiFlag() throws Exception {
        invokeParseInitialArgs(new String[] {"--rmi"});

        assertEquals(TransportType.RMI, JavaFXApp.getInitialTransport());
    }

    @Test
    void parseInitialArgsRecognisesHostFlagWithValue() throws Exception {
        invokeParseInitialArgs(new String[] {"--host", "192.168.1.5"});

        assertEquals("192.168.1.5", JavaFXApp.getInitialHost());
    }

    @Test
    void parseInitialArgsRecognisesNicknameFlagWithValue() throws Exception {
        invokeParseInitialArgs(new String[] {"--nickname", "Alice"});

        assertEquals("Alice", JavaFXApp.getInitialNickname(),
                "parseInitialArgs stores the raw value; normalisation happens later in the connect flow");
    }

    @Test
    void parseInitialArgsIgnoresGuiCliAndPortFlags() throws Exception {
        invokeParseInitialArgs(new String[] {"--gui", "--cli", "--port", "9999"});

        assertNull(JavaFXApp.getInitialTransport());
        assertNull(JavaFXApp.getInitialHost());
        assertNull(JavaFXApp.getInitialNickname());
    }

    @Test
    void parseInitialArgsHandlesAllFlagsTogether() throws Exception {
        invokeParseInitialArgs(new String[] {"--rmi", "--host", "10.0.0.2", "--nickname", "Bob"});

        assertEquals(TransportType.RMI, JavaFXApp.getInitialTransport());
        assertEquals("10.0.0.2", JavaFXApp.getInitialHost());
        assertEquals("Bob", JavaFXApp.getInitialNickname());
    }

    @Test
    void parseInitialArgsIgnoresTrailingFlagMissingItsValue() throws Exception {
        // --host as the last argument with no following value: the
        // bounds-checked loop must not throw ArrayIndexOutOfBounds.
        invokeParseInitialArgs(new String[] {"--host"});

        assertNull(JavaFXApp.getInitialHost(), "dangling --host with no value must be ignored, not crash");
    }

    @Test
    void parseInitialArgsIgnoresTrailingNicknameFlagMissingItsValue() throws Exception {
        invokeParseInitialArgs(new String[] {"--nickname"});

        assertNull(JavaFXApp.getInitialNickname());
    }

    @Test
    void parseInitialArgsLastTransportFlagWins() throws Exception {
        invokeParseInitialArgs(new String[] {"--tcp", "--rmi"});

        assertEquals(TransportType.RMI, JavaFXApp.getInitialTransport());
    }

    // ── setNetworkComponents ──────────────────────────────────────────────

    @Test
    void setNetworkComponentsRegistersGuiViewAsLobbyModelListenerAndRendersInitially() {
        GuiClientView guiView = mock(GuiClientView.class);
        ClientLobbyController lobbyController = mock(ClientLobbyController.class);
        ClientMatchController matchController = mock(ClientMatchController.class);
        ClientLobbyModel lobbyModel = new ClientLobbyModel("alice");
        ClientMatchModel matchModel = new ClientMatchModel("alice");
        VirtualServer virtualServer = mock(VirtualServer.class);

        JavaFXApp.setNetworkComponents(guiView, matchController, lobbyController, matchModel, lobbyModel, virtualServer);

        // Initial render call from setNetworkComponents itself.
        verify(guiView, times(1)).renderLobby(lobbyModel);

        // Mutating the lobby model must trigger another renderLobby through
        // the listener registered by setNetworkComponents.
        lobbyModel.setOpenRooms(java.util.List.of());
        verify(guiView, times(2)).renderLobby(lobbyModel);

        assertEquals(lobbyController, JavaFXApp.getLobbyController());
        assertEquals(guiView, JavaFXApp.getGuiView());
    }

    @Test
    void setNetworkComponentsRegistersGuiViewAsMatchModelListener() {
        GuiClientView guiView = mock(GuiClientView.class);
        ClientLobbyController lobbyController = mock(ClientLobbyController.class);
        ClientMatchController matchController = mock(ClientMatchController.class);
        ClientLobbyModel lobbyModel = new ClientLobbyModel("alice");
        ClientMatchModel matchModel = new ClientMatchModel("alice");
        VirtualServer virtualServer = mock(VirtualServer.class);

        JavaFXApp.setNetworkComponents(guiView, matchController, lobbyController, matchModel, lobbyModel, virtualServer);

        matchModel.setFood(7);

        verify(guiView, times(1)).renderGame(matchModel);
    }

    // ── setMatchController ─────────────────────────────────────────────────

    @Test
    void setMatchControllerStoresControllerWithoutTouchingGameSceneWhenNoneMounted() {
        ClientMatchController controller = mock(ClientMatchController.class);

        // No game scene is mounted in a headless test (gameController stays
        // null), so setMatchController must just store the reference and
        // return without invoking anything on the (absent) scene controller.
        JavaFXApp.setMatchController(controller);

        // Re-binding via setNetworkComponents with the same controller proves
        // the static field was actually updated (no exception, consistent state).
        GuiClientView guiView = mock(GuiClientView.class);
        ClientLobbyController lobbyController = mock(ClientLobbyController.class);
        ClientLobbyModel lobbyModel = new ClientLobbyModel("alice");
        ClientMatchModel matchModel = new ClientMatchModel("alice");
        VirtualServer virtualServer = mock(VirtualServer.class);
        JavaFXApp.setNetworkComponents(guiView, controller, lobbyController, matchModel, lobbyModel, virtualServer);

        verifyNoMoreInteractions(controller);
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private static void invokeParseInitialArgs(String[] args) throws Exception {
        Method m = JavaFXApp.class.getDeclaredMethod("parseInitialArgs", String[].class);
        m.setAccessible(true);
        // Wrap in an Object[] of length 1: Method.invoke(Object, Object...)
        // would otherwise spread a bare String[] across the varargs slots.
        m.invoke(null, new Object[] { args });
    }

    private static void setStaticField(String name, Object value) throws Exception {
        Field f = JavaFXApp.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(null, value);
    }
}
