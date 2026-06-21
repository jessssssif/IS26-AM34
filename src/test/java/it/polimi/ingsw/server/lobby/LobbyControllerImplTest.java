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

class LobbyControllerImplTest {

    @Test
    void hostCanStartRoomAfterEnoughPlayersAreReady() {
        ServerRoomDirectory directory = new ServerRoomDirectory();
        LobbyView lobbyView = mock(LobbyView.class);
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        LobbyControllerImpl lobbyController = new LobbyControllerImpl(directory, lobbyView, registry);

        RoomId roomId = lobbyController.createRoom(new CreateRoomRequest("Alice", 3));
        lobbyController.joinRoom(new JoinRoomRequest("Bob", roomId));

        lobbyController.markReady("Alice", roomId, true);
        lobbyController.markReady("Bob", roomId, true);
        lobbyController.startRoom("Alice", roomId);

        assertTrue(directory.getRoom(roomId).orElseThrow().isInGame());
        verify(lobbyView).notifyRoomStarted(roomId);
    }
}
