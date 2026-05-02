package it.polimi.ingsw.server.handler.rmi;

import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.handler.tcp.CardStub;
import it.polimi.ingsw.server.network.*;
import it.polimi.ingsw.shared.handler.rmi.*;
import it.polimi.ingsw.shared.lobby.*;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.*;

import java.rmi.*;
import java.rmi.registry.*;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * RMI implementation of {@link ServerNetworkHandler} and {@link RemoteServerApi}.
 *
 * <h3>RMI protocol</h3>
 * <ol>
 *   <li>Client calls {@link #registerClient(String, RemoteClientCallback)}
 *       to provide its callback stub.</li>
 *   <li>Server creates a {@link ClientEventSink} that delegates pushes to
 *       the callback via {@link RemoteClientCallback#onServerEvent}.</li>
 *   <li>Client sends commands via {@link #submitLobbyRequest} or
 *       {@link #submitRoomRequest}.</li>
 *   <li>Server pushes events by calling {@code pushEvent} on the registered sink.</li>
 * </ol>
 *
 * <h3>Cross-machine connectivity</h3>
 * This class extends {@link java.rmi.server.UnicastRemoteObject}, which exports
 * itself as a remote object at construction time. The JVM embeds the server's
 * advertised IP inside the stubs it sends to clients; that IP is controlled by
 * the {@code java.rmi.server.hostname} system property. If the property is not
 * set the JVM falls back to {@code 127.0.0.1}, making the stubs unreachable
 * from any other machine. The property must therefore be set to the server's
 * LAN/public IP <em>before</em> {@link #start(int)} is called. This is handled
 * by {@code ServerMain}, which auto-detects the address via
 * {@code ServerMain.detectLocalAddress()} and exposes an {@code --rmi-host}
 * override flag for multi-homed machines.
 */
public class RmiServerNetworkHandler extends UnicastRemoteObject
        implements ServerNetworkHandler, RemoteServerApi {

    private final ServerConnectionRegistry connectionRegistry;
    private final LobbyService             lobbyService;
    private final ServerControllerApi      serverControllerApi;


    //  private final ConcurrentHashMap<String, ConnectionId> rmiConnections = new ConcurrentHashMap<>();

    // Mappa per tenere traccia delle connessioni RMI (nickname → callback)
    private final ConcurrentHashMap<String, RemoteClientCallback> rmiConnections = new ConcurrentHashMap<>();

    // pool centrale per eseguire le richieste in modo asincrono
    private final ExecutorService requestExecutor = Executors.newFixedThreadPool(20);

    // gestore heartbeat
    private final RmiHeartbeatManager heartbeatManager;


    private Registry rmiRegistry;
    private final String bindingName = "MesosServer";

    public RmiServerNetworkHandler(
            ServerConnectionRegistry connectionRegistry,
            LobbyService lobbyService,
            ServerControllerApi serverControllerApi
    ) throws RemoteException {
        super();
        this.connectionRegistry  = connectionRegistry;
        this.lobbyService        = lobbyService;
        this.serverControllerApi = serverControllerApi;

        // Inizializza heartbeat manager con callback di timeout
        // Usa la mappa dei client e un timeout che chiama doUnregister
        this.heartbeatManager = new RmiHeartbeatManager(rmiConnections, this::doUnregister);

    }

    // ── ServerNetworkHandler ───────────────────────────────────────────────

    @Override
    public void start(int registryPort) {
        try {
            rmiRegistry = LocateRegistry.createRegistry(registryPort);
            rmiRegistry.rebind(bindingName, this);
            System.out.println("[RmiServerNetworkHandler] Registered on port " + registryPort);
        } catch (RemoteException ex) {
            throw new IllegalStateException("Unable to start RMI handler", ex);
        }
    }

    @Override
    public void stop() {
        rmiConnections.keySet().forEach(this::doUnregister);
        if (rmiRegistry != null) {
            try { rmiRegistry.unbind(bindingName); } catch (Exception ignored) {}
        }
        requestExecutor.shutdown();
        heartbeatManager.shutdown();
    }

    @Override
    public void registerClient(ConnectionId id, String nickname,
                               ClientEventSink sink, TransportType type) {
        connectionRegistry.register(id, nickname, sink, type);
    }

    @Override public void unregisterClient(ConnectionId id)         { connectionRegistry.unregister(id); }
    @Override public void attachClientToRoom(String n, RoomId r)    { connectionRegistry.bindRoom(n, r); }
    @Override public void detachClientFromRoom(String n, RoomId r)  { connectionRegistry.unbindRoom(n, r); }

    @Override
    public void handleLobbyRequest(ConnectionId id, NetworkRequest request) {
        processLobby(connectionRegistry.getNickname(id).orElseThrow(), request);
    }

    @Override
    public void handleRoomRequest(ConnectionId id, RoomId roomId, NetworkRequest request) {
        processRoom(connectionRegistry.getNickname(id).orElseThrow(), roomId, request);
    }

    // ── RemoteServerApi ────────────────────────────────────────────────────

    @Override
    public void registerClient(String nickname, RemoteClientCallback callback) throws RemoteException {
        ConnectionId id = new ConnectionId("rmi-" + nickname);
        ClientEventSink sink = event -> {
            try {
                callback.onServerEvent(event);
                System.out.println("[RMI] Event sent to " + nickname);
            }catch (RemoteException ex) {
                System.err.println("[RMI] Push failed for " + nickname + ": " + ex.getMessage());
                doUnregister(nickname);
            }
        };
        rmiConnections.put(nickname, callback);
        registerClient(id, nickname, sink, TransportType.RMI);
        heartbeatManager.onClientRegister(nickname);
    }

    @Override
    public void unregisterClient(String nickname) throws RemoteException { doUnregister(nickname); }

    @Override
    public void submitLobbyRequest(NetworkRequest request) throws RemoteException {
        String nickname = requireNick(request);
        // MODIFICA: esegui asincrono tramite thread pool
        requestExecutor.submit(() -> {
            try {
                processLobby(nickname, request);
            } catch (Exception ex) {
                sendError(nickname, ex.getMessage());
            }
        });
    }

    @Override
    public void submitRoomRequest(RoomId roomId, NetworkRequest request)  throws RemoteException {
        String nickname = requireNick(request);
        requestExecutor.submit(() -> {
            try { processRoom(nickname, roomId != null ? roomId : request.roomId(), request); }
            catch (Exception ex) {
                sendError(nickname, ex.getMessage());
            }
        });
    }

    @Override
    public List<String> listOpenRoomIds() throws RemoteException {
        return lobbyService.listOpenRooms().stream()
                .map(r -> r.roomId().value())
                .toList();
    }

    @Override
    public void heartbeatPong(String nickname) throws RemoteException {
        heartbeatManager.recordPong(nickname);
    }

    // ── Dispatch ───────────────────────────────────────────────────────────

    private void processLobby(String nickname, NetworkRequest request) {
        Map<String,Object> p = payload(request);
        String action = norm(request.action());
        switch (action) {
            case "CREATE_ROOM" -> {
                int t = iP(p,"targetPlayers","playerCount");
                RoomId r = lobbyService.createRoom(new CreateRoomRequest(nickname, t, TransportType.RMI));
                attachClientToRoom(nickname, r);
            }
            case "JOIN_ROOM" -> { RoomId r=rId(request,p); lobbyService.joinRoom(new JoinRoomRequest(nickname,r)); attachClientToRoom(nickname,r); }
            case "LEAVE_ROOM"  -> { RoomId r=rId(request,p); lobbyService.leaveRoom(nickname,r); detachClientFromRoom(nickname,r); }
            case "MARK_READY"  -> lobbyService.markReady(nickname,rId(request,p),bP(p,"ready",true));
            case "START_ROOM"  -> lobbyService.startRoom(nickname,rId(request,p));
            case "LIST_OPEN_ROOMS" -> {
                var rooms=lobbyService.listOpenRooms();
                connectionRegistry.getSink(nickname).ifPresent(s->s.pushEvent(new NetworkEvent("ROOM_LIST",nickname,null,Map.of("rooms",rooms))));
            }
            default -> throw new IllegalArgumentException("Unknown lobby action: " + action);
        }
    }

    @SuppressWarnings("unused") // roomId carried for symmetry with TCP; routing is by nickname
    private void processRoom(String nickname, RoomId roomId, NetworkRequest request) {
        Map<String,Object> p = payload(request);
        String action = norm(request.action());
        switch (action) {
            case "COLOR_CHOICE" -> serverControllerApi.handleColorChoice(nickname,
                    Color.valueOf(sP(p,"color").toUpperCase(Locale.ROOT)));
            case "PLACE_TOTEM" -> {
                int tileIndex;
                if (p.containsKey("tileIndex")) {
                    tileIndex = ((Number)p.get("tileIndex")).intValue();
                }else if (p.containsKey("offerCard")) {
                    // se arriva un OfferCard guà completo ma non usiamo meglio l'indice
                    OfferCard oc = (OfferCard)p.get("offerCard");
                    tileIndex = oc.getLetterOrder();
                }else{
                    sendError(nickname, "Missing tileIndex or offerCard");
                    return;
                }

                serverControllerApi.handleTotemPlacement(nickname, tileIndex);


            }
            case "PICK_CARD" -> {
                boolean fu = bP(p, "fromUpperRow", true);

                Object obj = p.get("card");
                Card card;

                try {
                    card = (Card) obj;
                } catch (ClassCastException e) {
                    card = new CardStub(sP(p, "cardName"));
                }

                if (card == null) {
                    card = new CardStub(sP(p, "cardName"));
                }

                serverControllerApi.handleCardPick(nickname, card, fu);
            }
            case "EXTRA_CARD_PICK" -> {

                Object obj = p.get("card");
                Card card;

                try {
                    card = (Card) obj;
                } catch (ClassCastException e) {
                    card = new CardStub(sP(p, "cardName"));
                }

                if (card == null) {
                    card = new CardStub(sP(p, "cardName"));
                }

                serverControllerApi.handleExtraCardPick(nickname, card);
            }
            case "END_TURN"                          -> serverControllerApi.handleTurnEnd(nickname);
            case "EXTRA_TURN_SKIP","SKIP_EXTRA_TURN" -> serverControllerApi.handleExtraTurnSkip(nickname);
            default -> throw new IllegalArgumentException("Unknown room action: " + action);
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private void doUnregister(String nickname) {
        // Elimino solo una volta nickname
        if (rmiConnections.remove(nickname) == null) {
            return;
        }

        connectionRegistry.getConnectionId(nickname).ifPresent(connectionRegistry :: unregister);

        heartbeatManager.onClientUnregister(nickname);
    }


    private void sendError(String nickname, String message){
        connectionRegistry.getSink(nickname).ifPresent(s ->
                s.pushEvent(new NetworkEvent("ERROR", nickname, null, Map.of("message", message))));
    }

    private static String requireNick(NetworkRequest r) throws RemoteException {
        if (r.nickname() == null || r.nickname().isBlank())
            throw new RemoteException("nickname is required");
        return r.nickname();
    }

    private static String norm(String a) { return a==null?null:a.trim().toUpperCase(Locale.ROOT); }

    private static Map<String,Object> payload(NetworkRequest r) { return r.payload()==null?Map.of():r.payload(); }
    private static int iP(Map<String,Object> p,String...keys) {
        for(String k:keys){
            Object v=p.get(k);
            if ( v == null) continue ;
            try {
                return ((Number) v).intValue();
            }catch(ClassCastException e){
                throw new IllegalArgumentException("key "+k+" is not an integer");
            }
        }
        throw new IllegalArgumentException("Missing int: "+String.join("/",keys));
    }



    private static String sP(Map<String,Object> p,String key) {
        Object v=p.get(key);

        if ( v == null) throw new IllegalArgumentException("Missing key: "+key );

        try {
            return (String) v;
        } catch (ClassCastException e){
            throw new IllegalArgumentException("key "+key+" is not a String");
        }

    }

    private static boolean bP(Map<String,Object> p,String key ,boolean defaultValue) {
        Object v=p.get(key);
        if (v == null ) return defaultValue;
        try{
            return (Boolean) v;
        }catch (ClassCastException e){
            throw new IllegalArgumentException("key "+key+" is not a boolean");
        }
    }





    private static RoomId rId(NetworkRequest r,Map<String,Object> p) {
        if(r.roomId()!=null)
            return r.roomId();
        Object v=p.get("roomId");
        if (v == null)
            throw new IllegalArgumentException("Missing roomId in request");
        try {
            return new  RoomId((String)v);
        }catch (ClassCastException e){
            throw new IllegalArgumentException("roomId must be a string");
        }
    }
}
