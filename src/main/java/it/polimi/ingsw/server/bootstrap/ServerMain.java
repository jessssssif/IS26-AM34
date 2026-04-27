package it.polimi.ingsw.server.bootstrap;

import it.polimi.ingsw.server.handler.rmi.RmiServerNetworkHandler;
import it.polimi.ingsw.server.handler.tcp.TcpServerNetworkHandler;
import it.polimi.ingsw.server.lobby.LobbyServiceImpl;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.shared.handler.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.lobby.*;
import it.polimi.ingsw.shared.match.*;

import java.net.*;
import java.util.Enumeration;

/**
 * Server bootstrap. Starts TCP and/or RMI network handlers, then blocks.
 *
 * <pre>
 * Flags:
 *   --tcp-port  N          TCP listen port            (default 12345)
 *   --rmi-port  N          RMI registry port          (default 1099)
 *   --rmi-host  ADDRESS    Override RMI advertised IP (default: auto-detected)
 *   --tcp-only             Disable RMI handler
 *   --rmi-only             Disable TCP handler
 * </pre>
 *
 * <h3>RMI hostname resolution</h3>
 * Java RMI embeds the server's IP address inside every exported stub. If that
 * address is {@code 127.0.0.1} (the JVM default when the property is unset),
 * clients on other machines receive a stub that points back to localhost and
 * the subsequent RPC call fails. To fix this, {@link #detectLocalAddress()} is
 * called before the RMI registry is created: it walks the OS network interfaces
 * and returns the first non-loopback, non-link-local IPv4 address. The result
 * is written to the {@code java.rmi.server.hostname} system property, which the
 * JVM reads when building stubs. The detected address is printed at startup so
 * clients know which IP to connect to. Use {@code --rmi-host} to override if
 * the machine has multiple interfaces and the wrong one is selected.
 */
public final class ServerMain {

    private static final int DEFAULT_TCP_PORT = 12345;
    private static final int DEFAULT_RMI_PORT = 1099;

    private ServerMain() {}

    public static void main(String[] args) throws Exception {
        int     tcpPort = DEFAULT_TCP_PORT;
        int     rmiPort = DEFAULT_RMI_PORT;
        boolean noTcp   = false;
        boolean noRmi   = false;
        String  rmiHost = null;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--tcp-port"  -> tcpPort = Integer.parseInt(args[++i]);
                case "--rmi-port"  -> rmiPort = Integer.parseInt(args[++i]);
                case "--tcp-only"  -> noRmi = true;
                case "--rmi-only"  -> noTcp = true;
                case "--rmi-host"  -> rmiHost = args[++i];
            }
        }

        ServerRoomDirectory      roomDir  = createRoomDirectory();
        ServerConnectionRegistry registry = createConnectionRegistry();

        LobbyView    lobbyView    = new ServerLobbyViewAdapter(registry);
        LobbyService lobbyService = createLobbyService(roomDir, lobbyView, registry);
        ServerControllerApi ctrl  = createControllerApi(roomDir);

        if (!noTcp) { createTcpHandler(registry, lobbyService, ctrl).start(tcpPort); System.out.println("[Server] TCP port " + tcpPort); }
        if (!noRmi) {
            String hostname = (rmiHost != null && !rmiHost.isBlank()) ? rmiHost : detectLocalAddress();
            System.setProperty("java.rmi.server.hostname", hostname);
            System.out.println("[Server] RMI hostname: " + hostname);
            createRmiHandler(registry, lobbyService, ctrl).start(rmiPort);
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
     * Creates the lobby service.
     *
     * @param connectionRegistry required so that {@link LobbyServiceImpl#startRoom}
     *                           can wire the new GameStateController to the network.
     */
    public static LobbyService createLobbyService(
            ServerRoomDirectory roomDirectory,
            LobbyView lobbyView,
            ServerConnectionRegistry connectionRegistry
    ) {
        return new LobbyServiceImpl(roomDirectory, lobbyView, connectionRegistry);
    }

    public static ServerControllerApi createControllerApi(ServerRoomDirectory roomDirectory) {
        return new RoomRoutingControllerApi(roomDirectory);
    }

    public static ServerNetworkHandler createTcpHandler(ServerConnectionRegistry registry,
                                                        LobbyService lobbyService,
                                                        ServerControllerApi controllerApi) {
        return new TcpServerNetworkHandler(
                registry, lobbyService, controllerApi, new TcpMessageCodec());
    }

    public static ServerNetworkHandler createRmiHandler(ServerConnectionRegistry registry,
                                                        LobbyService lobbyService,
                                                        ServerControllerApi controllerApi) {
        try {
            return new RmiServerNetworkHandler(registry, lobbyService, controllerApi);
        } catch (java.rmi.RemoteException ex) {
            throw new IllegalStateException("Cannot create RMI handler", ex);
        }
    }

    private static String detectLocalAddress() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (SocketException ignored) {}
        try { return InetAddress.getLocalHost().getHostAddress(); }
        catch (UnknownHostException ignored) { return "localhost"; }
    }
}
