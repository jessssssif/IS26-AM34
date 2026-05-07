package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.JavaFXApp;

public class ConnectionSceneController {

    public void handleConnect(String ip, String nickname,String protoctol) {

        System.out.println("Attempting to connect to " + ip + " as " + nickname);
        // TODO
        try {
            JavaFXApp.showLobbyScene();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}