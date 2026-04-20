package it.polimi.ingsw.game.utility.json;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.game.model.dashboard.PositionCard;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class JSONManagerTest {
    @Test
    void deserializeHandlesAllCommandBranchesAndErrorPaths() {
        Dashboard dashboard = new Dashboard(
                new ArrayList<>(List.of(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false))),
                new ArrayList<>(List.of(new Hunter(Era.I, CardType.CHARACTER,  CharacterType.HUNTER, 2, false))),
                new OfferTrace(List.of(new OfferCard(null, 0, 1, 1, 0))),
                List.of(new PositionCard(3, 0, null), new PositionCard(0, -2, null)),
                new ArrayList<>(), new ArrayList<>(), null, new ArrayList<>(), new ArrayList<>(), Era.I
        );
        Player p1 = new Player("p1", Color.RED);
        p1.setColor(Color.RED);
        Player p2 = new Player("p2", Color.BLUE);
        p2.setColor(Color.BLUE);
        dashboard.initializeTurnOrderTile(List.of(p1, p2));
        GameStateController gsc = new GameStateController(List.of(p1, p2), dashboard);
        JSONManager json = new JSONManager(gsc, dashboard);

        assertDoesNotThrow(() -> json.deserialize("{\"command\":\"COLOR_CHOICE\",\"nickname\":\"p1\",\"color\":\"RED\"}"));
        assertDoesNotThrow(() -> json.deserialize("{\"command\":\"PLACE_TOTEM\",\"nickname\":\"p1\",\"tileIndex\":0}"));
        // PICK_CARD requires: cardType, cardName, fromUpperRow
        assertDoesNotThrow(() -> json.deserialize("{\"command\":\"PICK_CARD\",\"nickname\":\"p1\",\"cardType\":\"CHARACTER\",\"cardName\":\"HUNTER\",\"fromUpperRow\":true}"));
        assertDoesNotThrow(() -> json.deserialize("{\"command\":\"EXTRA_CARD_PICK\",\"nickname\":\"p1\",\"cardType\":\"CHARACTER\",\"cardName\":\"HUNTER\"}"));
        assertDoesNotThrow(() -> json.deserialize("{\"command\":\"END_TURN\",\"nickname\":\"p1\"}"));

        // error paths
        assertDoesNotThrow(() -> json.deserialize("{\"command\":\"PLACE_TOTEM\",\"nickname\":\"p1\",\"tileIndex\":999}"));
        assertDoesNotThrow(() -> json.deserialize("{\"command\":\"PICK_CARD\",\"nickname\":\"p1\",\"cardType\":\"CHARACTER\",\"cardName\":\"NOT_FOUND\",\"fromUpperRow\":true}"));
        assertDoesNotThrow(() -> json.deserialize("{\"command\":\"EXTRA_CARD_PICK\",\"nickname\":\"p1\",\"cardType\":\"CHARACTER\",\"cardName\":\"NOT_FOUND\"}"));
        assertDoesNotThrow(() -> json.deserialize("{\"command\":\"UNKNOWN\",\"nickname\":\"p1\"}"));
        assertDoesNotThrow(() -> json.deserialize("{\"not-json\":"));
    }
}
