package it.polimi.ingsw.game.utility.json;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.model.Command;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;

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
    private Dashboard dashboard;   // needed to resolve OfferCard / Card references from index
    private final ObjectMapper mapper = new ObjectMapper();
    private final EventHandler eventHandler;

    public JSONManager(GameStateController gameStateController, Dashboard dashboard) {
        this(gameStateController, dashboard, new EventHandlerImpl());
    }

    public JSONManager(GameStateController gameStateController, Dashboard dashboard,
                       EventHandler eventHandler) {
        this.gameStateController = gameStateController;
        this.dashboard           = dashboard;
        this.eventHandler        = eventHandler;
    }

    /**
     * Costruttore per quando il dashboard non è ancora disponibile
     * Usato in SocketClientHandler dove il dashboard viene settato dopo
     *
     * @param gameStateController il controller del gioco
     * @param eventHandler l'event handler per risposte unicast
     */
    public JSONManager(GameStateController gameStateController,
                       EventHandler eventHandler) {
        this.gameStateController = gameStateController;
        this.eventHandler = eventHandler;
        this.dashboard = null;  // sarà settato dopo con setDashboard()
    }

    /**
     * Imposta il dashboard dopo la creazione
     * Chiamato da SocketClientHandler quando il dashboard diventa disponibile
     *
     * @param dashboard il dashboard del gioco
     */
    public void setDashboard(Dashboard dashboard) {
        this.dashboard = dashboard;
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
                    String cardType  = node.get("cardType").asText();   // "BUILDING", "CHARACTER", "EVENT"
                    String cardName  = node.get("cardName").asText();   // "HUNT_BOOST", "HUNTER", ecc.
                    boolean fromUpper = node.get("fromUpperRow").asBoolean();
                    Card card = resolveCard(cardType, cardName, fromUpper);
                    if (card == null) { sendError(nickname, "Card not found"); return; }
                    gameStateController.handleCardPick(nickname, card, fromUpper);
                    break;
                }

                case EXTRA_CARD_PICK: {
                    String cardType = node.get("cardType").asText();
                    String cardName = node.get("cardName").asText();
                    Card card = resolveCard(cardType, cardName, true);
                    if (card == null) {
                        sendError(nickname, "Card not found: " + cardName);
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
    private Card resolveCard(String cardType, String cardName, boolean fromUpper) {
        List<Card> row = fromUpper
                ? dashboard.getUpperRowTotal()
                : dashboard.getLowerRowTotal();
        return row.stream()
                .filter(c -> c.getCardType().name().equals(cardType)
                        && c.toString().equals(cardName))
                .findFirst()
                .orElse(null);
    }

    private void sendError(String nickname, String message) {
        eventHandler.AddEvent("event",     "ERROR");
        eventHandler.AddEvent("recipient", nickname);
        eventHandler.AddEvent("message",   message);
        eventHandler.SendAllEvents();
    }
}