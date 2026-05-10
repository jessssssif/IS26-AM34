package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.JavaFXApp;
import it.polimi.ingsw.client.bootstrap.ClientMain;
import it.polimi.ingsw.client.handler.ClientEventDispatcher;
import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.lobby.ClientLobbyViewAdapter;
import it.polimi.ingsw.client.match.ClientModel;
import it.polimi.ingsw.client.match.ClientVirtualViewAdapter;
import it.polimi.ingsw.client.view.GuiClientView;
import it.polimi.ingsw.shared.protocol.TransportType;
import javafx.application.Platform;
import javafx.scene.control.Alert;

import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

public class ConnectionSceneController {

    public void handleConnect(String ip, String nickname, String protocol) {
        System.out.println("Attempting to connect to " + ip + " as " + nickname + " via " + protocol);

        new Thread(() -> {
            try {
                String host = (ip == null || ip.trim().isEmpty()) ? "localhost" : ip.trim();
                TransportType transport = "RMI".equalsIgnoreCase(protocol) ? TransportType.RMI : TransportType.TCP;
                int port = (transport == TransportType.RMI) ? 1099 : 12345;

                if (transport == TransportType.RMI) {
                    String callbackAddr = detectCallbackAddress(host);
                    System.setProperty("java.rmi.server.hostname", callbackAddr);
                }

                ClientNetworkHandler networkHandler = ClientMain.createNetworkHandler(transport);
                ClientLobbyModel lobbyModel = ClientMain.createLobbyModel(nickname);
                ClientModel gameModel = ClientMain.createGameModel(nickname);

                GuiClientView view = new GuiClientView();
                ClientVirtualViewAdapter gameAdapter = ClientMain.createGameAdapter(gameModel, view);
                ClientLobbyViewAdapter lobbyAdapter = ClientMain.createLobbyAdapter(lobbyModel, view);
                ClientEventDispatcher dispatcher = ClientMain.createDispatcher(gameAdapter, lobbyAdapter);

                networkHandler.setEventSink(dispatcher::dispatchEvent);
                networkHandler.connect(host, port, nickname);

                ClientLobbyController lobbyController = ClientMain.createLobbyController(networkHandler, lobbyModel);

                Platform.runLater(() -> {
                    JavaFXApp.setNetworkComponents(networkHandler, lobbyController, gameModel, lobbyModel);

                    lobbyController.refreshOpenRooms();
                    view.renderLobby(lobbyModel);
                });

            } catch (Exception e) {
                e.printStackTrace();
                Platform.runLater(() -> {
                    Alert alert = new Alert(Alert.AlertType.ERROR);
                    alert.setTitle("Connection Error");
                    alert.setHeaderText("Failed to connect to the server");
                    alert.setContentText(e.getMessage());
                    alert.showAndWait();
                });
            }
        }).start();
    }

    private String detectCallbackAddress(String serverHost) {
        try (DatagramSocket s = new DatagramSocket()) {
            s.connect(InetAddress.getByName(serverHost), 1);
            String addr = s.getLocalAddress().getHostAddress();
            if (addr != null && !addr.equals("0.0.0.0")) return addr;
        } catch (Exception ignored) {}
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress())
                        return addr.getHostAddress();
                }
            }
        } catch (Exception ignored) {}
        try { return InetAddress.getLocalHost().getHostAddress(); }
        catch (Exception ignored) { return "localhost"; }
    }
}