package it.polimi.ingsw.legacy.socket.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.game.controller.listener.EventHandler;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GESTORE DEGLI EVENTI PER IL SERVER TCP (BROADCAST/UNICAST)
 *
 * RESPONSABILITÀ:
 * 1. Riceve gli eventi da GameStateController
 * 2. Li serializza in formato JSON usando Jackson
 * 3. Li invia ai client TCP (broadcast se no recipient, unicast se c'è recipient)
 */


public class TCPServerEventHandler implements EventHandler {
    private final List<SocketClientHandler> clients;
    private final Map<String, SocketClientHandler> clientMap;
    private final Map<String, Object> current = new LinkedHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();

    public TCPServerEventHandler(List<SocketClientHandler> clients,
                                 Map<String, SocketClientHandler> clientMap) {
        this.clients = clients;
        this.clientMap = clientMap;
    }

    @Override
    public void AddEvent(String key, Object value) {
        current.put(key, value);
    }

    @Override
    public void SendAllEvents() {
        if (current.isEmpty()) return;
        try {


            String json = mapper.writeValueAsString(current);
            String recipient = (String) current.get("recipient");

            if (recipient != null) {
                SocketClientHandler target = clientMap.get(recipient);
                if (target != null) target.showUpdate(json);
            } else {
                for (SocketClientHandler client : clients) {
                    client.showUpdate(json);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            current.clear();
        }
    }

}

