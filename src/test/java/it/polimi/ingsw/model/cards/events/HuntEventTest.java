package it.polimi.ingsw.model.cards.events;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.cards.buildings.HuntBoost;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HuntEventTest {

    @Test
    void appliesBaseAndBuildingBonusesPerHunter() {
        Player player = new Player("p1", Color.RED);
        player.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        player.addCharacterCard(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        player.addBuildingCard(new HuntBoost(CardType.BUILDING, Era.I, BuildingName.HUNT_BOOST, 0));

        Hunt hunt = new Hunt(CardType.EVENT, Era.I, EventCardType.HUNT, 2);
        hunt.activateEffect(List.of(player), null);

        assertEquals(4, player.getFood());      // 2 hunters * (1 base + 1 bonus)
        assertEquals(6, player.getPrestige());  // 2 hunters * (2 base + 1 bonus)
    }
}
