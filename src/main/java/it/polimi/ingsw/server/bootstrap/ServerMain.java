package it.polimi.ingsw.server.bootstrap;

import it.polimi.ingsw.server.db.ResultRepository;
import it.polimi.ingsw.server.db.NoOpResultRepository;
import it.polimi.ingsw.server.db.SqlResultRepository;
import it.polimi.ingsw.server.transport.rmi.RmiServerTransport;
import it.polimi.ingsw.server.transport.tcp.TcpServerTransport;
import it.polimi.ingsw.server.lobby.LobbyServiceImpl;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.server.transport.ServerTransport;
import it.polimi.ingsw.server.lobby.ServerLobbyEventBroadcaster;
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

        LobbyView lobbyView = new ServerLobbyEventBroadcaster(registry);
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

    public static LobbyServiceImpl createLobbyService(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry,
            ResultRepository resultRepository
    ) {
        return new LobbyServiceImpl(roomDirectory, lobbyView, connectionRegistry, resultRepository);
    }

    public static ServerControllerApi createControllerApi(ServerRoomDirectory roomDirectory) {
        return new ServerControllerRouter(roomDirectory);
    }

    public static ServerTransport createTcpHandler(ServerConnectionRegistry registry,
                                                   ServerRequestRouter dispatcher,
                                                   ConnectionLifecycleHandler lifecycle,
                                                   LobbyView lobbyView) {
        return new TcpServerTransport(registry, dispatcher, new TcpMessageCodec(), lifecycle, lobbyView);
    }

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