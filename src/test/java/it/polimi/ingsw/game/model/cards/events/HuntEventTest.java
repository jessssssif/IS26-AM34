package it.polimi.ingsw.game.model.cards.events;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.buildings.HuntBoost;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HuntEventTest {
    @Test
    void appliesBaseAndBuildingBonusesPerHunter() {
        Player player = new Player("p1", Color.RED);
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        player.addCharacterCard(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        player.addBuildingCard(new HuntBoost(Era.I, CardType.BUILDING, BuildingName.HUNT_BOOST, 0));

        Hunt hunt = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 2);
        hunt.activateEffect(List.of(player), null);

        assertEquals(4, player.getFood());     // 2 hunters * (1 base + 1 bonus)
        assertEquals(6, player.getPrestige()); // 2 hunters * (2 base + 1 bonus)
    }
}
