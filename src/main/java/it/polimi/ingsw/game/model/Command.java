package it.polimi.ingsw.game.model;

// Commands sent by the client via JSON; JSONManager dispatches on this enum.
/**
 * Commands sent by clients via JSON to the server.
 * JSONManager dispatches on this enum to call the appropriate
 * GameStateController method.
 */
public enum Command {
    COLOR_CHOICE,   // preparation phase: the client chooses the totem colour
    PLACE_TOTEM,    // action phase: the client places the totem on an offer tile
    PICK_CARD,      // action phase: the client picks a card
    EXTRA_CARD_PICK, // extra card pick granted by an ExtraTurn building
    END_TURN        // action phase: the client signals end of turn (done picking)
}
