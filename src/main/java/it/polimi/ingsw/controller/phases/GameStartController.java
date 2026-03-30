package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.enums.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Handles the game-start phase: color/totem assignment and random placement
 * on the turn order tile.
 *
 * Each player picks a color from the client; once all players have chosen,
 * all totems are placed randomly on the turn order tile, defining the first
 * round's turn order.
 */
public class GameStartController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final Runnable onGameStarted;
    private final List<Integer> STARTING_FOOD = List.of(2, 3, 3, 4, 4);

    private final Set<Color> assignedColors = new HashSet<>();

    /**
     * @param players       all players (no color assigned yet)
     * @param dashboard     the game dashboard
     * @param onGameStarted callback invoked when all colors are chosen and totems placed
     */
    public GameStartController(List<Player> players, Dashboard dashboard, Runnable onGameStarted) {
        this.players = players;
        this.dashboard = dashboard;
        this.onGameStarted = onGameStarted;
    }

    /**
     * Called when a player chooses their color.
     * Once all players have chosen, totems are randomly placed on the turn order tile.
     */
    public void handleColorChoice(String nickname, Color color) {
        if (assignedColors.contains(color)) return; // already taken

        Player player = findByNickname(nickname);
        if (player == null) return;

        player.setColor(color);
        assignedColors.add(color);
        // TODO: view.notifyColorAssigned(nickname, color);

        if (assignedColors.size() == players.size()) {
            placeTotemRandomly();
        }
    }

    private void placeTotemRandomly() {
        List<Player> shuffled = new ArrayList<>(players);
        Collections.shuffle(shuffled);
        dashboard.initializeTurnOrderTile(shuffled);
        // 7. Distribute starting food
        for (int i = 0; i < shuffled.size(); i++) {
            shuffled.get(i).addFood(STARTING_FOOD.get(i));
        }

        // TODO: view.notifyTurnOrderDefined(shuffled.stream()
        //         .map(Player::getNickname).collect(Collectors.toList()));
        onGameStarted.run();
    }

    private Player findByNickname(String nickname) {
        return players.stream()
                .filter(p -> p.getNickname().equals(nickname))
                .findFirst()
                .orElse(null);
    }
}
