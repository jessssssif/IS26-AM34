package it.polimi.ingsw.shared.match.view;

import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.cards.buildings.HuntBoost;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Covers {@link CardViewBuilder#fromCard(it.polimi.ingsw.game.model.cards.Card)}:
 * mapping of each {@code Card} kind (character/building/event) to its
 * {@link CardView} wire shape, the {@code null}-in/{@code null}-out
 * contract, and the era-name extraction.
 */
class CardViewBuilderTest {

    @Test
    void fromCardReturnsNullForNullCard() {
        assertNull(CardViewBuilder.fromCard(null));
    }

    @Test
    void fromCardMapsCharacterCardToCharacterKindWithEraAndExtras() {
        Hunter hunter = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, true);

        CardView view = CardViewBuilder.fromCard(hunter);

        assertEquals("HUNTER", view.name());
        assertEquals("CHARACTER", view.kind());
        assertEquals("I", view.era());
        assertNull(view.food());
        assertNull(view.prestige());
        assertEquals("2", view.extras().get("playersNumber"));
        assertEquals("true", view.extras().get("meal"));
    }

    @Test
    void fromCardMapsBuildingCardToBuildingKindWithCostExtra() {
        HuntBoost building = new HuntBoost(Era.II, CardType.BUILDING, BuildingCardType.HUNT_BOOST, 3);

        CardView view = CardViewBuilder.fromCard(building);

        assertEquals("HUNT_BOOST", view.name());
        assertEquals("BUILDING", view.kind());
        assertEquals("II", view.era());
        assertEquals("3", view.extras().get("cost"));
    }

    @Test
    void fromCardMapsEventCardToEventKindWithoutTopLevelFoodOrPrestige() {
        Hunt hunt = new Hunt(Era.III, CardType.EVENT, EventCardType.HUNT, 3);

        CardView view = CardViewBuilder.fromCard(hunt);

        assertEquals("HUNT", view.name());
        assertEquals("EVENT", view.kind());
        assertEquals("III", view.era());
        assertNull(view.food());
        assertNull(view.prestige());
        assertEquals("3", view.extras().get("prestigePerHunter"));
    }
}
