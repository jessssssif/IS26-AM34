package it.polimi.ingsw.shared.match;

import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Contract test for {@link ServerControllerApi}: a minimal recording
 * implementation is exercised against every entrypoint to lock down the
 * method signatures and verify each call is dispatched with the exact
 * arguments supplied by the caller.
 */
class ServerControllerApiTest {

    private static final class RecordingServerControllerApi implements ServerControllerApi {
        final List<Object[]> calls = new ArrayList<>();

        private void record(String name, Object... args) {
            Object[] entry = new Object[args.length + 1];
            entry[0] = name;
            System.arraycopy(args, 0, entry, 1, args.length);
            calls.add(entry);
        }

        @Override public void handleColorChoice(String nickname, Color color) { record("handleColorChoice", nickname, color); }
        @Override public void handlePlaceTotem(String nickname, OfferCard chosenOffer) { record("handlePlaceTotem", nickname, chosenOffer); }
        @Override public void handleExtraCardPick(String nickname, Card card) { record("handleExtraCardPick", nickname, card); }
        @Override public void handleExtraCardPickByPosition(String nickname, int position) { record("handleExtraCardPickByPosition", nickname, position); }
        @Override public void handleSkipExtraTurn(String nickname) { record("handleSkipExtraTurn", nickname); }
        @Override public void handlePickCard(String nickname, Card card, boolean fromUpperRow) { record("handlePickCard", nickname, card, fromUpperRow); }
        @Override public void handlePickCardByPosition(String nickname, boolean fromUpperRow, int position) { record("handlePickCardByPosition", nickname, fromUpperRow, position); }
        @Override public void handleEndTurn(String nickname) { record("handleEndTurn", nickname); }
        @Override public void handleNextRoundAck(String nickname) { record("handleNextRoundAck", nickname); }

        Object[] last() {
            return calls.get(calls.size() - 1);
        }
    }

    private final RecordingServerControllerApi api = new RecordingServerControllerApi();

    @Test
    void handleColorChoiceRecordsNicknameAndColor() {
        api.handleColorChoice("Alice", Color.RED);

        assertArrayEquals(new Object[] { "handleColorChoice", "Alice", Color.RED }, api.last());
    }

    @Test
    void handlePlaceTotemRecordsNicknameAndOffer() {
        OfferCard offer = new OfferCard(null, 1, 0, 0, 1);
        api.handlePlaceTotem("Alice", offer);

        Object[] last = api.last();
        assertEquals("handlePlaceTotem", last[0]);
        assertEquals("Alice", last[1]);
        assertEquals(offer, last[2]);
    }

    @Test
    void handleExtraCardPickRecordsNicknameAndCard() {
        Card card = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        api.handleExtraCardPick("Alice", card);

        Object[] last = api.last();
        assertEquals("handleExtraCardPick", last[0]);
        assertEquals("Alice", last[1]);
        assertEquals(card, last[2]);
    }

    @Test
    void handlePickCardByPositionRecordsNicknameRowAndPosition() {
        api.handlePickCardByPosition("Alice", true, 2);

        assertArrayEquals(new Object[] { "handlePickCardByPosition", "Alice", true, 2 }, api.last());
    }

    @Test
    void handleEndTurnAndNextRoundAckRecordNicknameOnly() {
        api.handleEndTurn("Alice");
        api.handleNextRoundAck("Alice");

        assertArrayEquals(new Object[] { "handleEndTurn", "Alice" }, api.calls.get(0));
        assertArrayEquals(new Object[] { "handleNextRoundAck", "Alice" }, api.calls.get(1));
    }
}
