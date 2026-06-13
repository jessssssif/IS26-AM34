package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.ServerProxy;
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
 * {@link ClientMatchModel} snapshot before forwarding to {@link ServerProxy}.
 *
 * <p>Two kinds of behaviour are covered:
 * <ul>
 *   <li>Simple forwarders ({@code chooseColor}, {@code endTurn},
 *       {@code skipExtraTurn}, {@code sendNextRoundAck}) — verify the
 *       exact {@link ServerProxy} call and arguments, including the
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

    private ServerProxy serverProxy;
    private ClientMatchModel model;
    private DefaultClientMatchController controller;

    @BeforeEach
    void setUp() {
        serverProxy = mock(ServerProxy.class);
        model = new ClientMatchModel("alice");
        controller = new DefaultClientMatchController(serverProxy, model, ROOM_ID);
    }

    // ── Constructor null-checks ─────────────────────────────────────────

    @Test
    void constructorRejectsNullServerProxy() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientMatchController(null, model, ROOM_ID));
    }

    @Test
    void constructorRejectsNullModel() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientMatchController(serverProxy, null, ROOM_ID));
    }

    @Test
    void constructorRejectsNullRoomId() {
        assertThrows(NullPointerException.class,
                () -> new DefaultClientMatchController(serverProxy, model, null));
    }

    // ── chooseColor ──────────────────────────────────────────────────────

    @Test
    void chooseColorForwardsRoomIdAndColorToProxy() {
        controller.chooseColor(Color.RED);

        verify(serverProxy).chooseColor(ROOM_ID, Color.RED);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void chooseColorRejectsNullColorWithoutCallingProxy() {
        assertThrows(NullPointerException.class, () -> controller.chooseColor(null));
        verifyNoInteractions(serverProxy);
    }

    // ── placeTotem ───────────────────────────────────────────────────────

    @Test
    void placeTotemForwardsToProxyWhenNoOfferTilesBroadcastYet() {
        // Empty snapshot: the user is acting before OFFER_TILES_AVAILABLE,
        // so the controller lets the server reject it instead of validating locally.
        controller.placeTotem(2);

        verify(serverProxy).placeTotem(ROOM_ID, 2);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void placeTotemForwardsWhenTileIsFreeAndKnown() {
        model.setAvailableOfferTiles(List.of(
                new OfferTileView(1, "A", true, null, 0, 0, 1),
                new OfferTileView(2, "B", true, null, 1, 0, 0)
        ));

        controller.placeTotem(2);

        verify(serverProxy).placeTotem(ROOM_ID, 2);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void placeTotemRejectsUnknownLetterOrderWithoutCallingProxy() {
        model.setAvailableOfferTiles(List.of(
                new OfferTileView(1, "A", true, null, 0, 0, 1)
        ));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.placeTotem(99));

        assertTrue(ex.getMessage().contains("Unknown tile letterOrder: 99"));
        verifyNoInteractions(serverProxy);
    }

    @Test
    void placeTotemRejectsOccupiedTileWithoutCallingProxy() {
        model.setAvailableOfferTiles(List.of(
                new OfferTileView(1, "A", false, "RED", 0, 0, 1)
        ));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.placeTotem(1));

        assertTrue(ex.getMessage().contains("Tile A is already occupied by RED"));
        verifyNoInteractions(serverProxy);
    }

    // ── pickCardByPosition ───────────────────────────────────────────────

    @Test
    void pickCardByPositionForwardsWhenPositionIsPickable() {
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", 2, 1, Map.of());
        model.setBoardDisplay(List.of(hunter), List.of());
        model.setPickableCards(List.of(hunter), List.of());

        controller.pickCardByPosition(true, 1);

        verify(serverProxy).pickCard(ROOM_ID, true, 1);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void pickCardByPositionRejectsOutOfRangePositionWithoutCallingProxy() {
        model.setBoardDisplay(List.of(), List.of());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(true, 1));

        assertTrue(ex.getMessage().contains("Invalid position 1 for upper row"));
        verifyNoInteractions(serverProxy);
    }

    @Test
    void pickCardByPositionRejectsZeroPositionWithoutCallingProxy() {
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", 2, 1, Map.of());
        model.setBoardDisplay(List.of(hunter), List.of());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(true, 0));

        assertTrue(ex.getMessage().contains("Invalid position 0"));
        verifyNoInteractions(serverProxy);
    }

    @Test
    void pickCardByPositionRejectsEventCardWithoutCallingProxy() {
        CardView event = new CardView("FAMINE", "EVENT", "I", null, null, Map.of());
        model.setBoardDisplay(List.of(event), List.of());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(true, 1));

        assertTrue(ex.getMessage().contains("Event cards (FAMINE) are never pickable"));
        verifyNoInteractions(serverProxy);
    }

    @Test
    void pickCardByPositionRejectsCardNotInPickableSetWithoutCallingProxy() {
        CardView building = new CardView("HUT", "BUILDING", "I", null, 2, Map.of());
        model.setBoardDisplay(List.of(building), List.of());
        model.setPickableCards(List.of(), List.of()); // not affordable

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(true, 1));

        assertTrue(ex.getMessage().contains("Cannot pick HUT right now"));
        verifyNoInteractions(serverProxy);
    }

    @Test
    void pickCardByPositionUsesLowerRowWhenFromUpperRowIsFalse() {
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", 2, 1, Map.of());
        model.setBoardDisplay(List.of(), List.of(hunter));
        model.setPickableCards(List.of(), List.of(hunter));

        controller.pickCardByPosition(false, 1);

        verify(serverProxy).pickCard(ROOM_ID, false, 1);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void pickCardByPositionRejectsOutOfRangeInLowerRowMentionsLowerLabel() {
        model.setBoardDisplay(List.of(), List.of());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controller.pickCardByPosition(false, 1));

        assertTrue(ex.getMessage().contains("lower row"));
        assertTrue(ex.getMessage().contains("show lower"));
        verifyNoInteractions(serverProxy);
    }

    // ── pickExtraCardByPosition ──────────────────────────────────────────

    @Test
    void pickExtraCardByPositionForwardsWhenPositionIsPickable() {
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", 2, 1, Map.of());
        model.setBoardDisplay(List.of(hunter), List.of());
        model.setPickableCards(List.of(hunter), List.of());

        controller.pickExtraCardByPosition(true, 1);

        verify(serverProxy).pickExtraCard(ROOM_ID, 1);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void pickExtraCardByPositionRejectsInvalidPositionWithoutCallingProxy() {
        model.setBoardDisplay(List.of(), List.of());

        assertThrows(IllegalArgumentException.class,
                () -> controller.pickExtraCardByPosition(true, 5));

        verifyNoInteractions(serverProxy);
    }

    // ── Simple forwarders ────────────────────────────────────────────────

    @Test
    void endTurnForwardsRoomIdToProxy() {
        controller.endTurn();

        verify(serverProxy).endTurn(ROOM_ID);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void skipExtraTurnForwardsRoomIdToProxy() {
        controller.skipExtraTurn();

        verify(serverProxy).skipExtraTurn(ROOM_ID);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void sendNextRoundAckForwardsRoomIdToProxy() {
        controller.sendNextRoundAck();

        verify(serverProxy).sendNextRoundAck(ROOM_ID);
        verifyNoMoreInteractions(serverProxy);
    }

    @Test
    void differentMethodsDoNotCrossCallProxyMethods() {
        controller.endTurn();

        verify(serverProxy).endTurn(ROOM_ID);
        verify(serverProxy, org.mockito.Mockito.never()).skipExtraTurn(any());
        verify(serverProxy, org.mockito.Mockito.never()).chooseColor(any(), any());
    }
}
