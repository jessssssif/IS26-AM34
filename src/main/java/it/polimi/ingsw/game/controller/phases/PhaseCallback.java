package it.polimi.ingsw.game.controller.phases;

/**
 * Callback fired by a phase controller when done, so
 * {@link it.polimi.ingsw.game.controller.GameStateController} can move
 * to the next phase. Runs synchronously on the caller's thread.
 */
@FunctionalInterface
public interface PhaseCallback {
    void execute();
}
