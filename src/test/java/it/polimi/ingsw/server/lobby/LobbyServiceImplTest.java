package it.polimi.ingsw.server.lobby;

import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import it.polimi.ingsw.shared.lobby.JoinRoomRequest;

class LobbyServiceImplTest {

    @Test
    void hostCanStartRoomAfterEnoughPlayersAreReady() {
        ServerRoomDirectory directory = new ServerRoomDirectory();
        LobbyView lobbyView = mock(LobbyView.class);
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        LobbyServiceImpl lobbyService = new LobbyServiceImpl(directory, lobbyView, registry);

        RoomId roomId = lobbyService.createRoom(new CreateRoomRequest("Alice", 3));
        lobbyService.joinRoom(new JoinRoomRequest("Bob", roomId));

        lobbyService.markReady("Alice", roomId, true);
        lobbyService.markReady("Bob", roomId, true);
        lobbyService.startRoom("Alice", roomId);

        assertTrue(directory.getRoom(roomId).orElseThrow().isInGame());
        verify(lobbyView).notifyRoomStarted(roomId);
    }
}
