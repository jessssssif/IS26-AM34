package it.polimi.ingsw.server.bootstrap;

import it.polimi.ingsw.server.db.ResultRepository;
import it.polimi.ingsw.server.db.NoOpResultRepository;
import it.polimi.ingsw.server.db.SqlResultRepository;
import it.polimi.ingsw.server.transport.rmi.RmiServerTransport;
import it.polimi.ingsw.server.transport.tcp.TcpServerTransport;
import it.polimi.ingsw.server.lobby.LobbyServiceImpl;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.server.transport.ServerTransport;
import it.polimi.ingsw.server.lobby.LobbyBroadcaster;
import it.polimi.ingsw.server.match.ServerControllerRouter;
import it.polimi.ingsw.server.middleware.ServerExecutor;
import it.polimi.ingsw.server.middleware.ServerRequestRouter;
import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.lobby.*;
import it.polimi.ingsw.shared.match.*;
import it.polimi.ingsw.game.utility.ConfigLoader;

import java.io.*;
import java.net.*;
import java.rmi.RemoteException;
import java.util.*;

/**
 * Server bootstrap. Starts TCP and/or RMI handlers, then blocks.
 * <pre>
 *   --tcp-port N           TCP listen port(default 12345)
 *   --rmi-port N           RMI registry port(default 1099)
 *   --rmi-host ADDRESS     Override RMI advertised IP (default: auto-detected)
 *   --tcp-only / --rmi-only
 * </pre>
 *
 * <p>{@code java.rmi.server.hostname} is set from
 * {@link #selectRmiAddress(String)} (first non-loopback IPv4) before
 * the registry is created so clients on other machines get a usable stub.
 */
public final class ServerMain {

    private ServerMain() {}

    /**
     * Parses launch arguments, wires every server-side component together,
     * starts the requested transport(s), and blocks forever.
     *
     * <p>Argument parsing falls back to {@code config.properties} (via
     * {@link ConfigLoader}) for {@code tcp.port} and {@code rmi.port} when
     * the corresponding CLI flag is absent. The {@code --db-*} flags are
     * forwarded to {@link #createResultRepository} to decide between a SQL-
     * backed and a no-op {@link ResultRepository}.
     *
     * <p>Wiring order matters: the connection registry and room directory
     * are created first since every other component depends on them; the
     * {@link ServerExecutor}/{@link ServerRequestRouter} pair is the single
     * shared dispatch path used by both transports (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;7.1); and the
     * {@link ConnectionLifecycleHandler} is wired back into
     * {@code lobbyService} via a setter to break the cyclic dependency
     * between the two (the lobby service needs to cancel a pending suspend
     * timer on reconnect).
     *
     * @param args command-line arguments; see the class-level flag table
     * @throws Exception if an RMI transport cannot be created/exported or
     *                    the interactive RMI-address prompt fails to read
     */
    public static void main(String[] args) throws Exception {
        int tcpPort = ConfigLoader.getInt("tcp.port", 12345);
        int rmiPort = ConfigLoader.getInt("rmi.port", 1099);
        boolean noTcp = false;
        boolean noRmi = false;
        String rmiHost = null;
        String dbUrl = null;
        String dbUser = null;
        String dbPass = null;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--tcp-port" -> tcpPort = Integer.parseInt(args[++i]);
                case "--rmi-port" -> rmiPort = Integer.parseInt(args[++i]);
                case "--tcp-only" -> noRmi = true;
                case "--rmi-only" -> noTcp = true;
                case "--rmi-host" -> rmiHost = args[++i];
                case "--db-url" -> dbUrl = args[++i];
                case "--db-user" -> dbUser = args[++i];
                case "--db-password"-> dbPass = args[++i];
            }
        }

        ServerRoomDirectory roomDir = createRoomDirectory();
        ServerConnectionRegistry registry = createConnectionRegistry();

        ResultRepository resultRepository = createResultRepository(dbUrl, dbUser, dbPass);

        LobbyView lobbyView = new LobbyBroadcaster(registry);
        LobbyServiceImpl lobbyService = createLobbyService(roomDir, lobbyView, registry, resultRepository);
        ServerControllerApi ctrl = createControllerApi(roomDir);

        // Shared executor + single dispatcher used by every transport.
        ServerExecutor executor = new ServerExecutor();
        ServerRequestRouter dispatcher = new ServerRequestRouter(
                registry, lobbyService, ctrl, executor);

        // Maps transport disconnect → server reaction (leaveRoom pre-game, mark offline + suspend timer in-game).
        ConnectionLifecycleHandler lifecycle =
                new ConnectionLifecycleHandler(registry, roomDir, lobbyService);
        lifecycle.setLobbyView(lobbyView);
        // The lobby service needs to call the handler back on reconnect
        // to cancel the suspend timer (cyclic dependency, resolved via setter).
        lobbyService.setLifecycleHandler(lifecycle);

        if (!noTcp) {
            createTcpHandler(registry, dispatcher, lifecycle, lobbyView).start(tcpPort);
            System.out.println("[Server] TCP port " + tcpPort);
        }
        if (!noRmi) {
            String hostname = selectRmiAddress(rmiHost);
            System.setProperty("java.rmi.server.hostname", hostname);
            System.out.println("[Server] RMI hostname: " + hostname);
            createRmiHandler(registry, dispatcher, lobbyService, lifecycle, lobbyView).start(rmiPort);
            System.out.println("[Server] RMI port " + rmiPort);
        }

        System.out.println("[Server] Ready. Press Ctrl+C to exit.");
        Thread.currentThread().join();
    }

    // ── Factory methods ────────────────────────────────────────────────────

    /**
     * Creates the shared, process-wide room directory.
     *
     * <p>Extracted into a factory method (rather than inlined in
     * {@link #main}) so tests can construct the same wiring with stubbed
     * dependencies.
     *
     * @return a fresh, empty {@link ServerRoomDirectory}
     */
    public static ServerRoomDirectory createRoomDirectory() {
        return new ServerRoomDirectory();
    }

    /**
     * Creates the shared, process-wide connection registry — the single
     * source of truth for "who is connected and where" (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.2).
     *
     * @return a fresh, empty {@link ServerConnectionRegistry}
     */
    public static ServerConnectionRegistry createConnectionRegistry() {
        return new ServerConnectionRegistry();
    }

    /**
     * Selects and constructs the {@link ResultRepository} used to persist
     * end-game results and serve the leaderboard.
     *
     * <p>Decision logic (see {@code server.db} package docs for the two
     * implementations):
     * <ul>
     *   <li>CLI flags ({@code --db-url}, {@code --db-user},
     *       {@code --db-password}) take precedence over the corresponding
     *       {@code db.url}/{@code db.user}/{@code db.password} entries in
     *       {@code config.properties}.</li>
     *   <li>If {@code db.enabled=false} <em>and</em> {@code dbUrlOverride}
     *       is {@code null} (no CLI override was given), a
     *       {@link NoOpResultRepository} is returned: the game runs
     *       normally but results are silently discarded.</li>
     *   <li>Otherwise — either {@code db.enabled=true}, or a CLI flag
     *       forces the database on regardless of the config flag — a
     *       {@link SqlResultRepository} is constructed against the
     *       resolved JDBC URL/credentials.</li>
     * </ul>
     *
     * @param dbUrlOverride  {@code --db-url} value, or {@code null} if not given
     * @param dbUserOverride {@code --db-user} value, or {@code null} if not given
     * @param dbPassOverride {@code --db-password} value, or {@code null} if not given
     * @return a {@link SqlResultRepository} if persistence is enabled,
     *         otherwise a {@link NoOpResultRepository}
     */
    public static ResultRepository createResultRepository(
            String dbUrlOverride, String dbUserOverride, String dbPassOverride) {
        boolean enabled = Boolean.parseBoolean(
                ConfigLoader.getString("db.enabled", "false"));
        // CLI flags force the DB on even if config says disabled.
        if (!enabled && dbUrlOverride == null) {
            System.out.println("[Server] DB disabled — leaderboard will not be persisted.");
            return new NoOpResultRepository();
        }
        String url = dbUrlOverride != null ? dbUrlOverride
                : ConfigLoader.getString("db.url", "jdbc:mysql://localhost:3306/mesos");
        String user = dbUserOverride != null ? dbUserOverride
                : ConfigLoader.getString("db.user", "mesos");
        String pass = dbPassOverride != null ? dbPassOverride
                : ConfigLoader.getString("db.password", "mesos");
        System.out.println("[Server] DB enabled — " + url);
        return new SqlResultRepository(url, user, pass);
    }

    /**
     * Creates the lobby service that backs both transports' lobby
     * operations (create/join/leave/ready/start/reconnect).
     *
     * @param roomDirectory      shared room directory the service mutates
     * @param lobbyView          push surface for lobby lifecycle notifications
     * @param connectionRegistry shared connection registry used to resolve recipients
     * @param resultRepository   persistence target for end-game results
     * @return a new {@link LobbyServiceImpl} wired to the given collaborators
     */
    public static LobbyServiceImpl createLobbyService(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry,
            ResultRepository resultRepository
    ) {
        return new LobbyServiceImpl(roomDirectory, lobbyView, connectionRegistry, resultRepository);
    }

    /**
     * Creates the single {@link ServerControllerApi} bean shared by every
     * transport for in-match requests.
     *
     * @param roomDirectory shared room directory used to resolve a player's
     *                       room and its {@code GameStateController}
     * @return a new {@link ServerControllerRouter}
     */
    public static ServerControllerApi createControllerApi(ServerRoomDirectory roomDirectory) {
        return new ServerControllerRouter(roomDirectory);
    }

    /**
     * Creates the TCP transport. Construction does not bind a socket; the
     * caller must still call {@code start(tcpPort)}.
     *
     * @param registry   connection registry the transport registers new sessions with
     * @param dispatcher shared request router every decoded request is forwarded to
     * @param lifecycle  connection-loss handler invoked by the session's close hook
     * @param lobbyView  push surface for lobby notifications
     * @return a new, unstarted {@link TcpServerTransport}
     */
    public static ServerTransport createTcpHandler(ServerConnectionRegistry registry,
                                                   ServerRequestRouter dispatcher,
                                                   ConnectionLifecycleHandler lifecycle,
                                                   LobbyView lobbyView) {
        return new TcpServerTransport(registry, dispatcher, new TcpMessageCodec(), lifecycle, lobbyView);
    }

    /**
     * Creates the RMI transport. Construction exports the remote object via
     * {@link java.rmi.server.UnicastRemoteObject}, so
     * {@code java.rmi.server.hostname} must already be set on the system
     * properties by the time this is called (see {@link #selectRmiAddress}).
     * The caller must still call {@code start(rmiPort)} to bind the registry.
     *
     * @param registry     connection registry the transport registers new clients with
     * @param dispatcher   shared request router every decoded request is forwarded to
     * @param lobbyService used by the RMI reconnect path to re-attach a returning player
     * @param lifecycle    connection-loss handler invoked on heartbeat timeout
     * @param lobbyView    push surface for lobby notifications
     * @return a new, unstarted {@link RmiServerTransport}
     * @throws IllegalStateException if exporting the remote object fails
     *         (wraps the underlying {@link RemoteException})
     */
    public static ServerTransport createRmiHandler(ServerConnectionRegistry registry,
                                                   ServerRequestRouter dispatcher,
                                                   LobbyService lobbyService,
                                                   ConnectionLifecycleHandler lifecycle,
                                                   LobbyView lobbyView) {
        try {
            return new RmiServerTransport(registry, dispatcher, lobbyService, lifecycle, lobbyView);
        } catch (RemoteException ex) {
            throw new IllegalStateException("Cannot create RMI transport", ex);
        }
    }

    /**
     * Resolves the IPv4 address that should be embedded into RMI client
     * stubs.
     *
     * <p>If {@code override} is non-blank it is returned as-is (the
     * {@code --rmi-host} flag). Otherwise this collects candidate
     * non-loopback IPv4 addresses via {@link #collectCandidateAddresses()}:
     * with zero candidates it falls back to {@code "localhost"}; with one,
     * that address is used directly; with several, LAN addresses
     * (RFC 1918 ranges, see {@link #isLan(String)}) are sorted first and the
     * operator is prompted interactively on {@code System.in} to pick one
     * (default: the first/best candidate if the input is blank or invalid).
     *
     * @param override {@code --rmi-host} value, or {@code null}/blank to auto-detect
     * @return the IPv4 address to set as {@code java.rmi.server.hostname}
     * @throws IOException if reading the interactive choice from
     *                      {@code System.in} fails
     */
    private static String selectRmiAddress(String override) throws IOException {
        if (override != null && !override.isBlank()) return override;

        List<String> candidates = collectCandidateAddresses();

        if (candidates.isEmpty()) return "localhost";
        if (candidates.size() == 1) return candidates.get(0);

        // Multiple interfaces: LAN addresses first, then others.
        candidates.sort((a, b) -> Boolean.compare(!isLan(a), !isLan(b)));

        System.out.println("[Server] Multiple interfaces detected. Which address should clients connect to?");
        for (int i = 0; i < candidates.size(); i++) {
            String tag = isLan(candidates.get(i)) ? " (LAN)" : " (VPN/other)";
            System.out.printf("  [%d] %s%s%n", i + 1, candidates.get(i), tag);
        }
        System.out.print("Choice [1]: ");
        System.out.flush();
        String line = new BufferedReader(new InputStreamReader(System.in)).readLine();
        if (line == null || line.isBlank()) return candidates.get(0);
        try {
            int choice = Integer.parseInt(line.trim());
            if (choice >= 1 && choice <= candidates.size()) return candidates.get(choice - 1);
        } catch (NumberFormatException ignored) {}
        return candidates.get(0);
    }

    /**
     * Enumerates this host's network interfaces and collects every
     * non-loopback, non-link-local IPv4 address.
     *
     * <p>IPv4 vs. IPv6 is distinguished by raw address length (4 vs. 16
     * bytes) rather than a runtime type check on {@link InetAddress}
     * subclasses — this reads cleanly as "we want a real, routable v4
     * address". If no such address is found on any interface, falls back
     * to {@link InetAddress#getLocalHost()}.
     *
     * @return candidate IPv4 addresses in interface-enumeration order,
     *         possibly empty only if every lookup fails
     */
    private static List<String> collectCandidateAddresses() {
        List<String> result = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    // IPv4 addresses are 4 bytes; IPv6 are 16. Filtering
                    // by raw-address length avoids a runtime type check
                    // and reads cleanly: we want a real, routable v4.
                    boolean isIPv4 = addr.getAddress().length == 4;
                    if (isIPv4
                            && !addr.isLoopbackAddress()
                            && !addr.isLinkLocalAddress()) {
                        result.add(addr.getHostAddress());
                    }
                }
            }
        } catch (SocketException ignored) {}
        if (result.isEmpty()) {
            try { result.add(InetAddress.getLocalHost().getHostAddress()); }
            catch (UnknownHostException ignored) {}
        }
        return result;
    }

    /**
     * Checks whether an IPv4 address falls within one of the private/LAN
     * ranges defined by RFC 1918 ({@code 10.0.0.0/8},
     * {@code 172.16.0.0/12}, {@code 192.168.0.0/16}). Used purely to order
     * the candidate list shown to the operator — LAN addresses are usually
     * the right choice for clients on the same network.
     *
     * @param ip dotted-decimal IPv4 address
     * @return {@code true} if {@code ip} is a private/LAN address;
     *         {@code false} if it is not, or if it cannot be parsed
     */
    private static boolean isLan(String ip) {
        try {
            byte[] b = InetAddress.getByName(ip).getAddress();
            int a = b[0] & 0xFF, c = b[1] & 0xFF;
            return a == 10
                    || (a == 172 && c >= 16 && c <= 31)
                    || (a == 192 && c == 168);
        } catch (UnknownHostException ignored) { return false; }
    }
}