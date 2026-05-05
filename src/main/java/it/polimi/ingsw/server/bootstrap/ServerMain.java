package it.polimi.ingsw.server.bootstrap;

import it.polimi.ingsw.server.db.GameResultRepository;
import it.polimi.ingsw.server.db.NoOpGameResultRepository;
import it.polimi.ingsw.server.db.SqlGameResultRepository;
import it.polimi.ingsw.server.transport.rmi.RmiServerTransport;
import it.polimi.ingsw.server.transport.tcp.TcpServerTransport;
import it.polimi.ingsw.server.lobby.LobbyServiceImpl;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.server.transport.ServerTransport;
import it.polimi.ingsw.server.lobby.LobbyEventBroadcaster;
import it.polimi.ingsw.server.match.RoomScopedServerController;
import it.polimi.ingsw.server.middleware.ServerExecutor;
import it.polimi.ingsw.server.middleware.ServerRequestDispatcher;
import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.lobby.*;
import it.polimi.ingsw.shared.match.*;
import it.polimi.ingsw.game.utility.ConfigLoader;

import java.io.*;
import java.net.*;
import java.util.*;

/**
 * Server bootstrap. Starts TCP and/or RMI network handlers, then blocks.
 * <p>
 * <pre>
 * Flags:
 *   --tcp-port  N          TCP listen port            (default 12345)
 *   --rmi-port  N          RMI registry port          (default 1099)
 *   --rmi-host  ADDRESS    Override RMI advertised IP (default: auto-detected)
 *   --tcp-only             Disable RMI handler
 *   --rmi-only             Disable TCP handler
 * </pre>
 * <p>
 * <h3>RMI hostname resolution</h3>
 * Java RMI embeds the server's IP address inside every exported stub.
 * If that address is {@code 127.0.0.1} (the JVM default when the
 * property is unset), clients on other machines would receive a stub
 * pointing back to localhost and the subsequent RPC call would fail.
 * To prevent this, {@link #selectRmiAddress(String)} is called before
 * the RMI registry is created: it walks the OS network interfaces and
 * returns the first non-loopback, non-link-local IPv4 address. The
 * result is written to {@code java.rmi.server.hostname}, which the
 * JVM reads when building stubs. The detected address is printed at
 * startup so clients know which IP to connect to. Use
 * {@code --rmi-host} to override if the machine has multiple
 * interfaces and the wrong one is selected.
 */
public final class ServerMain {

    private ServerMain() {}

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

        GameResultRepository resultRepository = createResultRepository(dbUrl, dbUser, dbPass);

        LobbyView lobbyView = new LobbyEventBroadcaster(registry);
        LobbyService lobbyService = createLobbyService(roomDir, lobbyView, registry, resultRepository);
        ServerControllerApi ctrl = createControllerApi(roomDir);

        // Single shared executor + single dispatch authority used by every transport.
        // Adding a new transport in the future is just a matter of decoding bytes
        // into a NetworkRequest and forwarding it to the dispatcher — no extra
        // switch statement, no extra thread pool.
        ServerExecutor executor = new ServerExecutor();
        ServerRequestDispatcher dispatcher = new ServerRequestDispatcher(
                registry, lobbyService, ctrl, executor);

        // Single point that maps a transport-side disconnect (TCP socket
        // close, RMI heartbeat timeout) to the right server reaction:
        // pre-game → leaveRoom (re-promotes host if needed); in-game →
        // forced turn-end. Shared by every transport.
        ConnectionLifecycleHandler lifecycle =
                new ConnectionLifecycleHandler(registry, roomDir, lobbyService);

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

    public static ServerRoomDirectory createRoomDirectory() {
        return new ServerRoomDirectory();
    }

    public static ServerConnectionRegistry createConnectionRegistry() {
        return new ServerConnectionRegistry();
    }

    /**
     * Creates the repository. CLI flags ({@code --db-url}, {@code --db-user},
     * {@code --db-password}) override {@code config.properties}. If none of
     * these are provided and {@code db.enabled=false} the no-op is returned.
     */
    public static GameResultRepository createResultRepository(
            String dbUrlOverride, String dbUserOverride, String dbPassOverride) {
        boolean enabled = Boolean.parseBoolean(
                ConfigLoader.getString("db.enabled", "false"));
        // CLI flags force the DB on even if config says disabled.
        if (!enabled && dbUrlOverride == null) {
            System.out.println("[Server] DB disabled — leaderboard will not be persisted.");
            return new NoOpGameResultRepository();
        }
        String url = dbUrlOverride != null ? dbUrlOverride
                : ConfigLoader.getString("db.url", "jdbc:mysql://localhost:3306/mesos");
        String user = dbUserOverride != null ? dbUserOverride
                : ConfigLoader.getString("db.user", "mesos");
        String pass = dbPassOverride != null ? dbPassOverride
                : ConfigLoader.getString("db.password", "mesos");
        System.out.println("[Server] DB enabled — " + url);
        return new SqlGameResultRepository(url, user, pass);
    }

    public static LobbyService createLobbyService(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry,
            GameResultRepository resultRepository
    ) {
        return new LobbyServiceImpl(roomDirectory, lobbyView, connectionRegistry, resultRepository);
    }

    /** @deprecated Use {@link #createLobbyService(ServerRoomDirectory, LobbyView, ServerConnectionRegistry, GameResultRepository)} */
    @Deprecated
    public static LobbyService createLobbyService(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry
    ) {
        return new LobbyServiceImpl(roomDirectory, lobbyView, connectionRegistry);
    }

    public static ServerControllerApi createControllerApi(ServerRoomDirectory roomDirectory) {
        return new RoomScopedServerController(roomDirectory);
    }

    public static ServerTransport createTcpHandler(ServerConnectionRegistry registry,
                                                   ServerRequestDispatcher dispatcher,
                                                   ConnectionLifecycleHandler lifecycle,
                                                   LobbyView lobbyView) {
        return new TcpServerTransport(registry, dispatcher, new TcpMessageCodec(), lifecycle, lobbyView);
    }

    public static ServerTransport createRmiHandler(ServerConnectionRegistry registry,
                                                   ServerRequestDispatcher dispatcher,
                                                   LobbyService lobbyService,
                                                   ConnectionLifecycleHandler lifecycle,
                                                   LobbyView lobbyView) {
        try {
            return new RmiServerTransport(registry, dispatcher, lobbyService, lifecycle, lobbyView);
        } catch (java.rmi.RemoteException ex) {
            throw new IllegalStateException("Cannot create RMI transport", ex);
        }
    }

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
