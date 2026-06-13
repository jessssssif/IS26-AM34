package it.polimi.ingsw.shared.match.view;

import java.io.Serializable;

import java.io.Serial;
/**
 * Turn-order entry shown to clients when the match starts. Carried by the
 * {@code "GAME_STARTED"} event's {@code turnOrder} list via
 * {@link it.polimi.ingsw.shared.match.VirtualView#notifyGameStarted}, and
 * by the {@code "GAME_STATE_SNAPSHOT"} reconnection snapshot alongside
 * {@link PlayerSnapshotView}.
 *
 * @param position the player's 1-based seat position in the play order
 * @param nickname the player's (normalised) nickname
 * @param color    the player's totem colour, as a
 *                 {@code game.model.enums.Color} name
 * @param food     the player's starting food for the match
 */
public record TurnOrderEntryView(
        int position,
        String nickname,
        String color,
        int food
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

