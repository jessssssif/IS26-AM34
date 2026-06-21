package it.polimi.ingsw.server.bootstrap;

import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.server.db.NoOpResultRepository;
import it.polimi.ingsw.server.db.ResultRepository;
import it.polimi.ingsw.server.db.SqlResultRepository;
import it.polimi.ingsw.server.lobby.LobbyControllerImpl;
import it.polimi.ingsw.server.lobby.ServerLobbyEventBroadcaster;
import it.polimi.ingsw.server.match.ServerControllerRouter;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.util.Properties;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;

/**
 * Tests for the testable slice of {@link ServerMain}: the
 * {@code createResultRepository} factory (DB config / CLI override →
 * {@link SqlResultRepository} vs {@link NoOpResultRepository}) and the
 * other small factory methods that wire up the lobby/controller beans.
 *
 * <p>The {@code db.enabled} / {@code db.url} / {@code db.user} /
 * {@code db.password} keys are temporarily overridden directly in
 * {@link ConfigLoader}'s backing {@link Properties} (same reflection
 * pattern used by {@code HeartbeatAndReconnectionTest}), then restored in
 * {@link #restoreConfig()} so other test classes see the real
 * {@code config.properties} values.
 */
class ServerMainTest {

    private static Properties configProperties() throws Exception {
        Field propertiesField = ConfigLoader.class.getDeclaredField("properties");
        propertiesField.setAccessible(true);
        return (Properties) propertiesField.get(null);
    }

    @AfterEach
    void restoreConfig() throws Exception {
        Properties props = configProperties();
        // Reload the real config.properties from the classpath so any
        // override made by a test is wiped, regardless of which keys
        // were touched.
        props.clear();
        try (var input = ConfigLoader.class.getClassLoader()
                .getResourceAsStream("config.properties")) {
            if (input != null) {
                props.load(input);
            }
        }
    }

    // ── createResultRepository ──────────────────────────────────────────

    @Test
    void dbDisabledAndNoOverrideReturnsNoOpRepository() throws Exception {
        Properties props = configProperties();
        props.setProperty("db.enabled", "false");

        ResultRepository repository = ServerMain.createResultRepository(null, null, null);

        assertInstanceOf(NoOpResultRepository.class, repository);
    }

    @Test
    void dbEnabledReturnsSqlRepositoryUsingConfigDefaults() throws Exception {
        Properties props = configProperties();
        props.setProperty("db.enabled", "true");
        props.setProperty("db.url", "jdbc:mysql://localhost:3306/mesos");
        props.setProperty("db.user", "mesos");
        props.setProperty("db.password", "mesos");

        ResultRepository repository = ServerMain.createResultRepository(null, null, null);

        assertInstanceOf(SqlResultRepository.class, repository);
    }

    @Test
    void dbDisabledButUrlOverrideForcesSqlRepository() throws Exception {
        Properties props = configProperties();
        props.setProperty("db.enabled", "false");

        // CLI flags force the DB on even if config says disabled.
        ResultRepository repository = ServerMain.createResultRepository(
                "jdbc:h2:mem:test", "sa", "");

        assertInstanceOf(SqlResultRepository.class, repository);
    }

    @Test
    void cliOverridesTakePrecedenceOverConfigValuesWhenDbEnabled() throws Exception {
        Properties props = configProperties();
        props.setProperty("db.enabled", "true");
        props.setProperty("db.url", "jdbc:mysql://localhost:3306/mesos");
        props.setProperty("db.user", "mesos");
        props.setProperty("db.password", "mesos");

        ResultRepository repository = ServerMain.createResultRepository(
                "jdbc:h2:mem:override", "override-user", "override-pass");

        assertInstanceOf(SqlResultRepository.class, repository);
        // The repository doesn't expose its fields; we only assert the type
        // and that construction succeeded without touching the real DB.
    }

    @Test
    void dbEnabledWithoutCliOverridesStillReturnsDistinctSqlRepositoryInstances() throws Exception {
        Properties props = configProperties();
        props.setProperty("db.enabled", "true");
        props.setProperty("db.url", "jdbc:mysql://localhost:3306/mesos");
        props.setProperty("db.user", "mesos");
        props.setProperty("db.password", "mesos");

        ResultRepository first = ServerMain.createResultRepository(null, null, null);
        ResultRepository second = ServerMain.createResultRepository(null, null, null);

        assertNotSame(first, second, "Each call must produce a fresh repository instance");
    }

    // ── Other factory methods ───────────────────────────────────────────

    @Test
    void createRoomDirectoryReturnsFreshInstanceEachCall() {
        ServerRoomDirectory first = ServerMain.createRoomDirectory();
        ServerRoomDirectory second = ServerMain.createRoomDirectory();

        assertNotNull(first);
        assertNotSame(first, second);
    }

    @Test
    void createConnectionRegistryReturnsFreshInstanceEachCall() {
        ServerConnectionRegistry first = ServerMain.createConnectionRegistry();
        ServerConnectionRegistry second = ServerMain.createConnectionRegistry();

        assertNotNull(first);
        assertNotSame(first, second);
    }

    @Test
    void createLobbyControllerWiresProvidedDependencies() {
        ServerRoomDirectory roomDirectory = ServerMain.createRoomDirectory();
        ServerConnectionRegistry registry = ServerMain.createConnectionRegistry();
        LobbyView lobbyView = new ServerLobbyEventBroadcaster(registry);
        ResultRepository resultRepository = new NoOpResultRepository();

        LobbyControllerImpl lobbyController = ServerMain.createLobbyController(
                roomDirectory, lobbyView, registry, resultRepository);

        assertNotNull(lobbyController);
    }

    @Test
    void createControllerApiReturnsServerControllerRouter() {
        ServerRoomDirectory roomDirectory = ServerMain.createRoomDirectory();

        ServerControllerApi controllerApi = ServerMain.createControllerApi(roomDirectory);

        assertInstanceOf(ServerControllerRouter.class, controllerApi);
    }
}
