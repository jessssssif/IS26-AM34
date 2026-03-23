package it.polimi.ingsw.utility.json;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.controller.GameStateController;
import it.polimi.ingsw.model.Command;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.enums.Color;

import java.util.List;

/**
 * Deserialises incoming JSON messages from clients and dispatches
 * them to {@link GameStateController}.
 *
 * Expected JSON envelope:
 * <pre>
 * {
 *   "command": "COLOR_CHOICE | PLACE_TOTEM | PICK_CARD | END_TURN",
 *   "nickname": "Player1",
 *   ... (command-specific fields)
 * }
 * </pre>
 *
 */
public class JSONManager {

    private final GameStateController gameStateController;
    private final Dashboard dashboard;   // needed to resolve OfferCard / Card references from index
    private final List<Card> allVisibleCards;   // upper+lower snapshot, refreshed externally
    private final ObjectMapper mapper = new ObjectMapper();

    public JSONManager(GameStateController gameStateController, Dashboard dashboard) {
        this.gameStateController = gameStateController;
        this.dashboard           = dashboard;
        this.allVisibleCards     = null; // populated on first use via dashboard
    }

    /**
     * Deserialises and dispatches a raw JSON string received from a client.
     *
     * @param json the raw JSON string
     */
    public void deserialize(String json) {
        try {
            JsonNode node    = mapper.readTree(json);
            String commandStr = node.get("command").asText();
            String nickname   = node.get("nickname").asText();
            Command command   = Command.valueOf(commandStr);

            switch (command) {

                case COLOR_CHOICE: {
                    Color color = Color.valueOf(node.get("color").asText());
                    gameStateController.handleColorChoice(nickname, color);
                    break;
                }

                case PLACE_TOTEM: {
                    // Client sends the letterOrder index of the chosen offer tile
                    int tileIndex = node.get("tileIndex").asInt();
                    OfferCard chosenOffer = resolveOfferCard(tileIndex);
                    if (chosenOffer == null) {
                        sendError(nickname, "Invalid offer tile index: " + tileIndex);
                        return;
                    }
                    gameStateController.handleTotemPlacement(nickname, chosenOffer);
                    break;
                }

                case PICK_CARD: {
                    String  cardLabel    = node.get("cardLabel").asText();
                    boolean fromUpperRow = node.get("fromUpperRow").asBoolean();
                    Card card = resolveCard(cardLabel, fromUpperRow);
                    if (card == null) {
                        sendError(nickname, "Card not found: " + cardLabel);
                        return;
                    }
                    gameStateController.handleCardPick(nickname, card, fromUpperRow);
                    break;
                }

                case EXTRA_CARD_PICK: {
                    String cardLabel = node.get("cardLabel").asText();
                    Card card = resolveCard(cardLabel, true);
                    if (card == null) {
                        sendError(nickname, "Card not found: " + cardLabel);
                        return;
                    }
                    gameStateController.handleExtraCardPick(nickname, card);
                    break;
                }

                case END_TURN: {
                    gameStateController.handleTurnEnd(nickname);
                    break;
                }

                default:
                    sendError(nickname, "Unknown command: " + commandStr);
            }

        } catch (Exception e) {
            System.err.println("[JSONManager] Parse error: " + e.getMessage());
        }
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    /**
     * Resolves an OfferCard from its letterOrder index.
     * Returns null if the index is out of range.
     */
    private OfferCard resolveOfferCard(int letterOrder) {
        for (OfferCard oc : dashboard.getOfferTrace().getOfferCards()) {
            if (oc.getLetterOrder() == letterOrder) return oc;
        }
        return null;
    }

    /**
     * Finds a card by its label in the current visible rows.
     * Returns null if no match found.
     */
    private Card resolveCard(String label, boolean fromUpperRow) {
        List<Card> row = fromUpperRow
                ? dashboard.getUpperRowTotal()
                : dashboard.getLowerRowTotal();
        for (Card card : row) {
            String typeLabel = card.getCardType().name();
            String objectLabel = card.toString();
            if (typeLabel.equalsIgnoreCase(label) || objectLabel.equalsIgnoreCase(label)) {
                return card;
            }
        }
        return null;
    }

    private void sendError(String nickname, String message) {
        System.out.println("[→ " + nickname + "] "
                + "{\"event\":\"ERROR\",\"message\":\"" + message + "\"}");
    }
}
