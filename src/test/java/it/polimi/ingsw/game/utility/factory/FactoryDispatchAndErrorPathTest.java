package it.polimi.ingsw.game.utility.factory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import it.polimi.ingsw.game.utility.json.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Cross-cutting dispatch-table and error-path coverage for
 * {@link EventFactory}, {@link CharacterFactory}, {@link BuildingFactory},
 * {@link DashboardFactory} and {@link JsonParser}.
 *
 * <p>Each {@code *Factory.create(...)} method dispatches on an enum
 * argument; this class exercises every branch of that dispatch (one call
 * per enum constant) plus the shared error paths: {@code null} type
 * arguments, an unknown {@code targetType} string, and instantiation of
 * the utility classes' private constructors via reflection.
 */
class FactoryDispatchAndErrorPathTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void eventFactoryCoversAllPublicBranches() throws Exception {
        JsonNode hunt = mapper.readTree("{\"prestige\":2}");
        JsonNode paintings = mapper.readTree("{\"penaltyThreshold\":1,\"prestigeLoss\":3,\"prestigeGain\":2}");
        JsonNode ritual = mapper.readTree("{\"gainPrestige\":4,\"losePrestige\":2}");
        JsonNode sust = mapper.readTree("{\"pointLostPerCharacter\":2}");

        EventCard e1 = EventFactory.create(EventCardType.HUNT, Era.I, hunt);
        EventCard e2 = EventFactory.create(EventCardType.PAINTINGS, Era.I, paintings);
        EventCard e3 = EventFactory.create(EventCardType.RITUAL, Era.I, ritual);
        EventCard e4 = EventFactory.create(EventCardType.SUSTENANCE, Era.I, sust);

        assertNotNull(e1);
        assertNotNull(e2);
        assertNotNull(e3);
        assertNotNull(e4);
    }

    @Test
    void characterFactoryCoversAllPublicBranches() throws Exception {
        CharacterCard c1 = CharacterFactory.create(CharacterType.HUNTER, Era.I, 2, mapper.readTree("{\"meal\":true}"));
        CharacterCard c2 = CharacterFactory.create(CharacterType.SHAMAN, Era.I, 2, mapper.readTree("{\"stars\":2}"));
        CharacterCard c3 = CharacterFactory.create(CharacterType.CONSTRUCTOR, Era.I, 2, mapper.readTree("{\"discount\":1,\"prestige\":2}"));
        CharacterCard c4 = CharacterFactory.create(CharacterType.INVENTOR, Era.I, 2, mapper.readTree("{\"icon\":\"BREAD\"}"));
        CharacterCard c5 = CharacterFactory.create(CharacterType.ARTIST, Era.I, 2, mapper.readTree("{}"));
        CharacterCard c6 = CharacterFactory.create(CharacterType.PICKER, Era.I, 2, mapper.readTree("{\"discountOnFeedEvent\":3}"));

        assertNotNull(c1);
        assertNotNull(c2);
        assertNotNull(c3);
        assertNotNull(c4);
        assertNotNull(c5);
        assertNotNull(c6);
    }

    @Test
    void buildingFactoryCoversAllPublicBranches() throws Exception {
        BuildingCard b1 = BuildingFactory.create(BuildingCardType.SET6CHARACTER, Era.I, mapper.readTree("{\"food\":5,\"cost\":2}"));
        BuildingCard b2 = BuildingFactory.create(BuildingCardType.DISCOUNT_SUSTENTANCE, Era.I, mapper.readTree("{\"cost\":2,\"targetType\":\"ARTIST\"}"));
        BuildingCard b3 = BuildingFactory.create(BuildingCardType.ENDING6CHARACTER, Era.I, mapper.readTree("{\"cost\":2}"));
        BuildingCard b4 = BuildingFactory.create(BuildingCardType.ENDING_BOOST, Era.I, mapper.readTree("{\"cost\":2}"));
        BuildingCard b5 = BuildingFactory.create(BuildingCardType.ENDING_CHARACTERS, Era.I, mapper.readTree("{\"cost\":2,\"targetType\":\"HUNTER\",\"ppPerCharacter\":2}"));
        BuildingCard b6 = BuildingFactory.create(BuildingCardType.EXTRA_TURN, Era.I, mapper.readTree("{\"cost\":2}"));
        BuildingCard b7 = BuildingFactory.create(BuildingCardType.HUNT_BOOST, Era.I, mapper.readTree("{\"cost\":2}"));
        BuildingCard b8 = BuildingFactory.create(BuildingCardType.INVENTOR_PAIR, Era.I, mapper.readTree("{\"cost\":2,\"food\":3}"));
        BuildingCard b9 = BuildingFactory.create(BuildingCardType.PAINTING_BOOST, Era.I, mapper.readTree("{\"cost\":2}"));
        BuildingCard b10 = BuildingFactory.create(BuildingCardType.RITUAL_BOOST, Era.I, mapper.readTree("{\"cost\":2}"));
        BuildingCard b11 = BuildingFactory.create(BuildingCardType.RITUAL_SHIELD, Era.I, mapper.readTree("{\"cost\":2}"));
        BuildingCard b12 = BuildingFactory.create(BuildingCardType.SET_ENDING_POINTS, Era.I, mapper.readTree("{\"cost\":2}"));
        BuildingCard b13 = BuildingFactory.create(BuildingCardType.SHAMAN_DOMINANCE, Era.I, mapper.readTree("{\"cost\":2}"));
        BuildingCard b14 = BuildingFactory.create(BuildingCardType.TOTEM_BONUS, Era.I, mapper.readTree("{\"cost\":2}"));

        assertNotNull(b1); assertNotNull(b2); assertNotNull(b3); assertNotNull(b4); assertNotNull(b5);
        assertNotNull(b6); assertNotNull(b7); assertNotNull(b8); assertNotNull(b9); assertNotNull(b10);
        assertNotNull(b11); assertNotNull(b12); assertNotNull(b13); assertNotNull(b14);
    }

    @Test
    @SuppressWarnings("ConstantConditions")
        // ↑ The three null arguments below are the POINT of the test: we
        // verify each factory's null-guard throws NPE. IntelliJ flags the
        // calls because the factory parameters are annotated @NotNull, but
        // an NPE on null IS the contract being checked here.
    void factoryErrors() {
        assertThrows(NullPointerException.class, () -> EventFactory.create(null, Era.I, mapper.readTree("{}")));
        assertThrows(NullPointerException.class, () -> CharacterFactory.create(null, Era.I, 2, mapper.readTree("{}")));
        assertThrows(NullPointerException.class, () -> BuildingFactory.create(null, Era.I, mapper.readTree("{}")));

        assertThrows(IllegalArgumentException.class, () -> BuildingFactory.create(BuildingCardType.DISCOUNT_SUSTENTANCE, Era.I, mapper.readTree("{\"cost\":1, \"targetType\":\"UNKNOWN\"}")));
    }

    @Test
    void matcherForCoversAllTypes() throws Exception {
        String[] types = {"HUNTER", "ARTIST", "CONSTRUCTOR", "INVENTOR", "PICKER", "SHAMAN"};
        for (String t : types) {
            JsonNode mNode = mapper.readTree("{\"cost\":1, \"targetType\":\"" + t + "\"}");
            assertNotNull(BuildingFactory.create(BuildingCardType.DISCOUNT_SUSTENTANCE, Era.I, mNode));
        }
    }

    @Test
    void utilityFactoriesHavePrivateConstructor() throws Exception {
        for (Class<?> cls : new Class[]{EventFactory.class, CharacterFactory.class, BuildingFactory.class, DashboardFactory.class}) {
            var ctor = cls.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertThrows(java.lang.reflect.InvocationTargetException.class, ctor::newInstance,
                    cls.getSimpleName() + " constructor should refuse instantiation");
        }
    }

    @Test
    void jsonLoaderThrowsOnMissingResource() {
        JsonParser loader = new JsonParser();
        assertThrows(Exception.class, () -> loader.loadCharacters("does/not/exist.json"));
    }
}