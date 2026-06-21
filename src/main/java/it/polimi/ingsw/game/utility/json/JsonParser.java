package it.polimi.ingsw.game.utility.json;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.game.utility.factory.BuildingFactory;
import it.polimi.ingsw.game.utility.factory.CharacterFactory;
import it.polimi.ingsw.game.utility.factory.EventFactory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class JsonParser {
    private final ObjectMapper mapper = new ObjectMapper();

    public List<CharacterCard> loadCharacters(String path) throws Exception {
        List<CharacterCard> list = new ArrayList<>();
        JsonNode root = load(path);
        for (JsonNode node : root) {
            CharacterType type = CharacterType.valueOf(node.get("type").asText());
            Era era = Era.valueOf(node.get("era").asText());
            int playersNumber = node.get("playersNumber").asInt();
            list.add(CharacterFactory.create(type, era, playersNumber, node));
        }
        return list;
    }

    public List<BuildingCard> loadBuildings(String path) throws Exception {
        List<BuildingCard> list = new ArrayList<>();
        JsonNode root = load(path);
        for (JsonNode node : root) {
            BuildingCardType name = BuildingCardType.valueOf(node.get("name").asText());
            Era era = Era.valueOf(node.get("era").asText());
            list.add(BuildingFactory.create(name, era, node));
        }
        return list;
    }

    public List<EventCard> loadEvents(String path) throws Exception {
        List<EventCard> list = new ArrayList<>();
        JsonNode root = load(path);
        for (JsonNode node : root) {
            EventCardType type = EventCardType.valueOf(node.get("type").asText());
            Era era = Era.valueOf(node.get("era").asText());
            list.add(EventFactory.create(type, era, node));
        }
        return list;
    }

    private JsonNode load(String path) throws Exception {
        InputStream is = getClass().getResourceAsStream(path);
        return mapper.readTree(is);
    }
}
