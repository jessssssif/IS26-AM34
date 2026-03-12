package it.polimi.ingsw.utility.json;

import it.polimi.ingsw.controller.GameStateController;
import it.polimi.ingsw.model.Command;


// classe che si occupa di deeserializzare i json in arrivo dal client
//e di chiamare i metodi del controller per modificare lo stato del model
//avrà dentro i vari if in base alla richiesta presente nel client come ENUM
public class JSONManager {
    GameStateController gameStateController;

    public deserialize(String json) {
        // Use a JSON library to parse the JSON string and create a JSONEvent object
        // For example, using Gson:
        // Gson gson = new Gson();
        // JSONEvent event = gson.fromJson(json, JSONEvent.class);
        //

        if (COMMAND == Command.PICK_CARD) {
            // Handle pick card event

          if( gameStateController.canPlayerPickCard(event.sender)){
              gameStateController.pickCard(event.sender, Card card);

          }

        } else if (COMMAND == Command.PUT_TOTEM) {
            // Handle put totem event
        }
    }
}
