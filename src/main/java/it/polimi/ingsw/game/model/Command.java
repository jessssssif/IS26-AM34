package it.polimi.ingsw.game.model;

//cosa vuole fare il client in arrivo dal json che farà chiamaere le fasi del controller
/**
 * Commands sent by clients via JSON to the server.
 * JSONManager dispatches on this enum to call the appropriate
 * GameStateController method.
 */
public enum Command {
    COLOR_CHOICE,   // fase preparazione: il client sceglie il colore del totem
    PLACE_TOTEM,    // fase azione: il client posiziona il totem su una tessera offerta
    PICK_CARD,      // fase azione: il client pesca una carta
    EXTRA_CARD_PICK, //client ha pesca extra per building
    END_TURN        // fase azione: il client segnala fine turno (fine pescaggio)
}
