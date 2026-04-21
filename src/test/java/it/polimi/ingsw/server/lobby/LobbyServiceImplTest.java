package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class LobbyServiceImplTest {

    @Test
    void hostCanStartRoomAfterEnoughPlayersAreReady() {
        ServerRoomDirectory directory = new ServerRoomDirectory();
        LobbyView lobbyView = mock(LobbyView.class);
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        LobbyServiceImpl lobbyService = new LobbyServiceImpl(directory, lobbyView, registry);

        RoomId roomId = lobbyService.createRoom(new CreateRoomRequest("Alice", 3, TransportType.TCP));
        lobbyService.joinRoom(new it.polimi.ingsw.shared.lobby.JoinRoomRequest("Bob", roomId));

        lobbyService.markReady("Alice", roomId, true);
        lobbyService.markReady("Bob", roomId, true);
        lobbyService.startRoom("Alice", roomId);

        assertTrue(directory.getRoom(roomId).orElseThrow().isInGame());
        verify(lobbyView).notifyRoomStarted(roomId);
    }
}
