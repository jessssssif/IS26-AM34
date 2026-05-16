package it.polimi.ingsw.shared.match.view;

import java.io.Serializable;
import java.util.List;

/**
 * Full state of one player, sent to a reconnecting client so it can
 * rebuild its model without replaying every past event.
 */
public record PlayerSnapshotView(
        String nickname,
        String color,
        int food,
        int prestige,
        List<CardView> characters,
        List<CardView> buildings
) implements Serializable {}
