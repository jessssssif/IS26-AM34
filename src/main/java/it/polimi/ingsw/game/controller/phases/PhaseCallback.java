package it.polimi.ingsw.game.controller.phases;

/**
 * Callback invocato da un controller di fase quando ha terminato il suo lavoro
 * e il coordinatore ({@link it.polimi.ingsw.game.controller.GameStateController})
 * deve passare alla fase successiva.
 *
 * Esempi di utilizzo:
 * <pre>
 *   // in GameStateController:
 *   PhaseCallback onRoundEnded  = endRoundPhase::handle;
 *   PhaseCallback onNewRound    = this::onNewRoundReady;
 *   PhaseCallback onGameOver    = endGamePhase::handle;
 *   PhaseCallback onGameStarted = this::onGameStarted;
 * </pre>
 */
@FunctionalInterface
public interface PhaseCallback {

    /**
     * Esegue la transizione di fase.
     * Viene chiamato sempre nel thread del chiamante (nessuna concorrenza).
     */
    void execute();
}
