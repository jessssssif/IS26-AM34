package it.polimi.ingsw.game.model.enums;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class EnumIntegrityTest {
    @Test
    public void testEnumIntegrity() {
        for (Era e : Era.values()) assertNotNull(Era.valueOf(e.name()));
        for (CardType c : CardType.values()) assertNotNull(CardType.valueOf(c.name()));
        for (CharacterType ct : CharacterType.values()) assertNotNull(CharacterType.valueOf(ct.name()));
        for (Color c : Color.values()) assertNotNull(Color.valueOf(c.name()));
        for (EventCardType ect : EventCardType.values()) assertNotNull(EventCardType.valueOf(ect.name()));
        for (BuildingCardType bn : BuildingCardType.values()) assertNotNull(BuildingCardType.valueOf(bn.name()));
        for (InventorIcon ii : InventorIcon.values()) assertNotNull(InventorIcon.valueOf(ii.name()));
        for (CardChoice cc : CardChoice.values()) assertNotNull(CardChoice.valueOf(cc.name()));
    }
}
