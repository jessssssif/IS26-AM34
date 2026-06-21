package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.VirtualServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * Tests for {@link DefaultClientMatchController}, the in-game command
 * controller that validates user intent against the local
 * {@link ClientMatchModel} snapshot before forwarding to {@link VirtualServer}.
 *
 * <p>Two kinds of behaviour are covered:
 * <ul>
 *   <li>Simple forwarders ({@code chooseColor}, {@code endTurn},
 *       {@code skipExtraTurn}, {@code sendNextRoundAck}) — verify the
 *       exact {@link VirtualServer} call and arguments, including the
 *       constructor-bound {@link RoomId}.</li>
 *   <li>Validated commands ({@code placeTotem}, {@code pickCardByPosition},
 *       {@code pickExtraCardByPosition}) — verify both the "happy path"
 *       forwarding and every {@link IllegalArgumentException} the client-side
 *       pre-check can raise, using a {@link ClientMatchModel} populated via its
 *       real setters (no mocking of the model: it is a plain data holder).</li>
 * </ul>
 */
class DefaultClientMatchControllerTest {

    private static final RoomId ROOM_ID = new RoomId("room-1");

    private VirtualServer virtualServer;
    private ClientMatchModel model;
    private DefaultClientMatchController controller;

    @BeforeEach
    void setUp() {
        virtualServer = mock(VirtualServer.class);
        model = new ClientMatchModel("alice");
        controller = new DefaultClientMatchController(virtualServer, model, ROOM_ID);
    }

    // ── Constructor null-checks ─────────────────────────────────────────

    @Test
    void constructorRejectsNullVirtualServer() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientMatchController(null, model, ROOM_ID));
    }

    @Test
    void constructorRejectsNullModel() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientMatchController(virtualServer, null, ROOM_ID));
    }

    @Test
    void constructorRejectsNullRoomId() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientMatchController(virtualServer, model, null));
    }

    // ── chooseColor ──────────────────────────────────────────────────────

    @Test
    void chooseColorForwardsRoomIdAndColorToProxy() {
        controller.chooseColor(Color.RED);

        verify(virtualServer).chooseColor(ROOM_ID, Color.RED);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void chooseColorRejectsNullColorWithoutCallingProxy() {
        assertThrows(NullPointerException.class, () -> controller.chooseColor(null));
        verifyNoInteractions(virtualServer);
    }

    // ── placeTotem ───────────────────────────────────────────────────────

    @Test
    void placeTotemForwardsToProxyWhenNoOfferTilesBroadcastYet() {
        // Empty snapshot: the user is acting before OFFER_TILES_AVAILABLE,
        // so the controller lets the server reject it instead of validating locally.
        controller.placeTotem(2);

        verify(virtualServer).placeTotem(ROOM_ID, 2);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void placeTotemForwardsWhenTileIsFreeAndKnown() {
        model.setAvailableOfferTiles(List.of(
                new OfferTileView(1, "A", true, null, 0, 0, 1),
                new OfferTileView(2, "B", true, null, 1, 0, 0)
        ));

        controller.placeTotem(2);

        verify(virtualServer).placeTotem(ROOM_ID, 2);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void placeTotemRejectsUnknownLetterOrderWithoutCallingProxy() {
        model.setAvailableOfferTiles(List.of(
                new OfferTileView(1, "A", true, null, 0, 0, 1)
        ));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.placeTotem(99));

        assertTrue(ex.getMessage().contains("Unknown tile letterOrder: 99"));
        verifyNoInteractions(virtualServer);
    }

    @Test
    void placeTotemRejectsOccupiedTileWithoutCallingProxy() {
        model.setAvailableOfferTiles(List.of(
                new OfferTileView(1, "A", false, "RED", 0, 0, 1)
        ));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.placeTotem(1));

        assertTrue(ex.getMessage().contains("Tile A is already occupied by RED"));
        verifyNoInteractions(virtualServer);
    }

    // ── pickCardByPosition ───────────────────────────────────────────────

    @Test
    void pickCardByPositionForwardsWhenPositionIsPickable() {
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", 2, 1, Map.of());
        model.setBoardDisplay(List.of(hunter), List.of());
        model.setPickableCards(List.of(hunter), List.of());

        controller.pickCardByPosition(true, 1);

        verify(virtualServer).pickCard(ROOM_ID, true, 1);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void pickCardByPositionRejectsOutOfRangePositionWithoutCallingProxy() {
        model.setBoardDisplay(List.of(), List.of());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(true, 1));

        assertTrue(ex.getMessage().contains("Invalid position 1 for upper row"));
        verifyNoInteractions(virtualServer);
    }

    @Test
    void pickCardByPositionRejectsZeroPositionWithoutCallingProxy() {
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", 2, 1, Map.of());
        model.setBoardDisplay(List.of(hunter), List.of());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(true, 0));

        assertTrue(ex.getMessage().contains("Invalid position 0"));
        verifyNoInteractions(virtualServer);
    }

    @Test
    void pickCardByPositionRejectsEventCardWithoutCallingProxy() {
        CardView event = new CardView("FAMINE", "EVENT", "I", null, null, Map.of());
        model.setBoardDisplay(List.of(event), List.of());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(true, 1));

        assertTrue(ex.getMessage().contains("Event cards (FAMINE) are never pickable"));
        verifyNoInteractions(virtualServer);
    }

    @Test
    void pickCardByPositionRejectsCardNotInPickableSetWithoutCallingProxy() {
        CardView building = new CardView("HUT", "BUILDING", "I", null, 2, Map.of());
        model.setBoardDisplay(List.of(building), List.of());
        model.setPickableCards(List.of(), List.of()); // not affordable

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(true, 1));

        assertTrue(ex.getMessage().contains("Cannot pick HUT right now"));
        verifyNoInteractions(virtualServer);
    }

    @Test
    void pickCardByPositionUsesLowerRowWhenFromUpperRowIsFalse() {
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", 2, 1, Map.of());
        model.setBoardDisplay(List.of(), List.of(hunter));
        model.setPickableCards(List.of(), List.of(hunter));

        controller.pickCardByPosition(false, 1);

        verify(virtualServer).pickCard(ROOM_ID, false, 1);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void pickCardByPositionRejectsOutOfRangeInLowerRowMentionsLowerLabel() {
        model.setBoardDisplay(List.of(), List.of());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(false, 1));

        assertTrue(ex.getMessage().contains("lower row"));
        assertTrue(ex.getMessage().contains("show lower"));
        verifyNoInteractions(virtualServer);
    }

    // ── pickExtraCardByPosition ──────────────────────────────────────────

    @Test
    void pickExtraCardByPositionForwardsWhenPositionIsPickable() {
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", 2, 1, Map.of());
        model.setBoardDisplay(List.of(hunter), List.of());
        model.setPickableCards(List.of(hunter), List.of());

        controller.pickExtraCardByPosition(true, 1);

        verify(virtualServer).pickExtraCard(ROOM_ID, 1);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void pickExtraCardByPositionRejectsInvalidPositionWithoutCallingProxy() {
        model.setBoardDisplay(List.of(), List.of());

        assertThrows(IllegalArgumentException.class,
                () -> controller.pickExtraCardByPosition(true, 5));

        verifyNoInteractions(virtualServer);
    }

    // ── Simple forwarders ────────────────────────────────────────────────

    @Test
    void endTurnForwardsRoomIdToProxy() {
        controller.endTurn();

        verify(virtualServer).endTurn(ROOM_ID);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void skipExtraTurnForwardsRoomIdToProxy() {
        controller.skipExtraTurn();

        verify(virtualServer).skipExtraTurn(ROOM_ID);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void sendNextRoundAckForwardsRoomIdToProxy() {
        controller.sendNextRoundAck();

        verify(virtualServer).sendNextRoundAck(ROOM_ID);
        verifyNoMoreInteractions(virtualServer);
    }

    @Test
    void differentMethodsDoNotCrossCallProxyMethods() {
        controller.endTurn();

        verify(virtualServer).endTurn(ROOM_ID);
        verify(virtualServer, org.mockito.Mockito.never()).skipExtraTurn(any());
        verify(virtualServer, org.mockito.Mockito.never()).chooseColor(any(), any());
    }
}
