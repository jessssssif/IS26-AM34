/**
 * JavaFX GUI infrastructure shared across scenes.
 *
 * <p>{@link it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor} is a
 * single shared daemon worker used by every scene controller for short
 * background tasks — typically network calls triggered from button
 * handlers — so controllers can off-load work from the JavaFX Application
 * Thread without each one spawning its own thread.
 *
 * <p>The actual scene controllers (one per FXML screen, plus rendering and
 * notification helpers) live in
 * {@link it.polimi.ingsw.client.view.gui.controller}. Scene-switching is
 * orchestrated by {@link it.polimi.ingsw.client.bootstrap.JavaFXApp}, and
 * {@link it.polimi.ingsw.client.view.GuiClientView} decides which scene to
 * show based on lobby/match model state.
 *
 * <h2>Why background work funnels through one executor</h2>
 * {@code GuiBackgroundExecutor} pairs with the constraint in
 * {@link it.polimi.ingsw.client.observer} that {@code ModelListener}
 * implementations must be cheap: a scene controller's button handler runs on
 * the JavaFX Application Thread, so any {@code ServerProxy} call (network
 * I/O) must leave that thread via {@code GuiBackgroundExecutor.submit}, and
 * any resulting UI update must return to it via {@code Platform.runLater}. A
 * single shared daemon worker — rather than one thread per controller — keeps
 * the number of background threads bounded regardless of how many scenes
 * exist, and its daemon flag means it never blocks JVM shutdown.
 *
 * @see it.polimi.ingsw.client.view.gui.controller
 * @see it.polimi.ingsw.client.bootstrap.JavaFXApp
 */
package it.polimi.ingsw.client.view.gui;
