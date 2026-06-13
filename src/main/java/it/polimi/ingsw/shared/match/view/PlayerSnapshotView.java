package it.polimi.ingsw.shared.match.view;

import java.io.Serializable;
import java.util.List;

/**
 * Full state of one player, sent to a reconnecting client so it can
 * rebuild its model without replaying every past event. One entry in the
 * {@code players} list of the {@code "GAME_STATE_SNAPSHOT"} event, sent by
 * {@code GameStateController} on {@code RECONNECT}
 * (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1).
 *
 * @param nickname   the player's (normalised) nickname
 * @param color      the player's totem colour, as a
 *                   {@code game.model.enums.Color} name, or {@code null}
 *                   if no colour has been assigned yet
 * @param food       the player's current food
 * @param prestige   the player's current prestige
 * @param characters the {@link CardView}s of every character the player
 *                   has collected so far
 * @param buildings  the {@link CardView}s of every building the player
 *                   has constructed so far
 */
public record PlayerSnapshotView(
        String nickname,
        String color,
        int food,
        int prestige,
        List<CardView> characters,
        List<CardView> buildings
) implements Serializable {}
