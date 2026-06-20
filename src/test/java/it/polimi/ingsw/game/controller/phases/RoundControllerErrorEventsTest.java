package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.testutil.RecordingEventSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

public class RoundControllerErrorEventsTest {

    private RoundController roundController;
    private Dashboard dashboard;
    private List<Player> players;
    private RecordingEventSender eventSender;

    @BeforeEach
    public void setup() {
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        dashboard = setup.dashboard;
        players = setup.players;
        // Assign colors to ensure turn order is established
        for (int i = 0; i < players.size(); i++) {
            players.get(i).setColor(Color.values()[i]);
        }
        dashboard.initializeTurnOrderTile(players);

        // Ensure rows have character cards for mandatory pick tests
        dashboard.clearUpperRow();
        dashboard.clearLowerRow();
        dashboard.placeOnUpperRow(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        dashboard.placeOnLowerRow(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));

        eventSender = new RecordingEventSender();
        roundController = new RoundController(players, dashboard, () -> {}, eventSender);
    }

    private OfferCard findOfferTile(Predicate<OfferCard> predicate) {
        return dashboard.getOfferTrace().getOfferCards().stream()
                .filter(predicate)
                .findFirst()
                .orElseThrow();
    }

    private void startPhase2(OfferCard firstTile, OfferCard secondTile) {
        List<Player> turnOrder = dashboard.getPlayersInTurnOrder(players);
        roundController.handlePlaceTotem(turnOrder.get(0).getNickname(), firstTile);
        roundController.handlePlaceTotem(turnOrder.get(1).getNickname(), secondTile);
    }

    private void assertErrorMessage(String expected) {
        assertTrue(eventSender.events().stream().anyMatch(e ->
                        "ERROR".equals(e.get("event")) && expected.equals(e.get("message"))),
                "Expected error message: " + expected);
    }

    private void assertErrorContains(String fragment) {
        assertTrue(eventSender.events().stream().anyMatch(e -> {
                    Object message = e.get("message");
                    if (!"ERROR".equals(e.get("event"))) return false;
                    try {
                        return ((String) message).contains(fragment);
                    } catch (ClassCastException | NullPointerException notAString) {
                        return false;
                    }
                }),
                "Expected error containing: " + fragment);
    }

    @Test
    public void testhandlePlaceTotemErrors() {
        roundController.handlePlaceTotem("Unknown", null);
        assertErrorMessage("Unknown player.");

        eventSender.reset();
        List<Player> turnOrder = dashboard.getPlayersInTurnOrder(players);
        Player notFirst = turnOrder.get(1);
        roundController.handlePlaceTotem(notFirst.getNickname(), dashboard.getOfferTrace().getOfferCards().get(0));
        assertErrorContains("Not your turn to place");
    }

    @Test
    public void testhandlePickCardUnknownPlayer() {
        roundController.handlePickCard("Unknown", null, true);
        assertErrorMessage("Unknown player.");
    }

    @Test
    public void testhandlePickCardNotYourTurn() {
        eventSender.reset();
        OfferCard lowerOnly = findOfferTile(tile -> tile.getPicksFromUpper() == 0 && tile.getPicksFromLower() > 0);
        OfferCard upperOnly = findOfferTile(tile -> tile.getPicksFromUpper() > 0 && tile != lowerOnly);
        startPhase2(lowerOnly, upperOnly);

        List<Player> actionOrder = dashboard.getPlayersInOfferOrder(players);
        Player second = actionOrder.get(1);

        roundController.handlePickCard(second.getNickname(), dashboard.getUpperRowTotal().get(0), true);
        assertErrorMessage("Not your turn to pick cards.");
    }

    @Test
    public void testhandlePickCardLimitErrors() {
        OfferCard lowerOnly = findOfferTile(tile -> tile.getPicksFromUpper() == 0 && tile.getPicksFromLower() > 0);
        OfferCard upperOnly = findOfferTile(tile -> tile.getPicksFromUpper() > 0 && tile != lowerOnly);
        startPhase2(lowerOnly, upperOnly);

        List<Player> actionOrder = dashboard.getPlayersInOfferOrder(players);
        Player first = actionOrder.get(0);
        OfferCard firstTile = dashboard.getOfferCardForPlayer(first);

        eventSender.reset();
        if (firstTile.getPicksFromUpper() == 0) {
            roundController.handlePickCard(first.getNickname(), dashboard.getUpperRowTotal().get(0), true);
            assertErrorContains("maximum");
            assertErrorContains("upper row");
        } else {
            roundController.handlePickCard(first.getNickname(), dashboard.getLowerRowTotal().get(0), false);
            assertErrorContains("maximum");
            assertErrorContains("lower row");
        }
    }

    @Test
    public void testhandlePickCardUnavailableCard() {
        OfferCard upperOnly = findOfferTile(tile -> tile.getPicksFromUpper() > 0 && tile.getPicksFromLower() == 0);
        OfferCard otherTile = findOfferTile(tile -> tile != upperOnly);
        startPhase2(upperOnly, otherTile);

        List<Player> actionOrder = dashboard.getPlayersInOfferOrder(players);
        Player first = actionOrder.get(0);
        OfferCard firstTile = dashboard.getOfferCardForPlayer(first);

        eventSender.reset();
        Card fakeCard = new Hunter(Era.III, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        boolean fromUpper = firstTile.getPicksFromUpper() > 0;
        roundController.handlePickCard(first.getNickname(), fakeCard, fromUpper);
        assertErrorContains("Selected card is not available");
        assertErrorContains(fromUpper ? "upper row" : "lower row");
    }

    @Test
    public void testMandatoryPickViolation() {
        // Advance to Phase 2
        List<Player> turnOrder = dashboard.getPlayersInTurnOrder(players);
        roundController.handlePlaceTotem(turnOrder.get(0).getNickname(), dashboard.getOfferTrace().getOfferCards().get(0));
        roundController.handlePlaceTotem(turnOrder.get(1).getNickname(), dashboard.getOfferTrace().getOfferCards().get(1));

        Player first = dashboard.getPlayersInOfferOrder(players).get(0);

        eventSender.reset();
        // Attempt to end turn without picking characters if available
        roundController.handleEndTurn(first.getNickname());
        assertErrorContains("must pick all available Character cards");
    }

    @Test
    public void testExtraTurnErrors() {
        roundController.handleExtraCardPick(players.get(0).getNickname(), null);
        assertErrorMessage("Not your extra turn.");

        eventSender.reset();
        roundController.handleSkipExtraTurn(players.get(0).getNickname());
        assertErrorMessage("Not your extra turn.");
    }

    @Test
    public void testhandleEndTurnErrors() {
        roundController.handleEndTurn("Unknown");
        assertErrorMessage("Unknown player.");

        eventSender.reset();
        roundController.handleEndTurn(players.get(0).getNickname());
        // It's placement phase, so it's not Phase 2 turn yet
        assertErrorMessage("Not your turn.");
    }
}
