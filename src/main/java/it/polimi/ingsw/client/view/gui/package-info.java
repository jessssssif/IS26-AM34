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
 * @see it.polimi.ingsw.client.view.gui.controller
 * @see it.polimi.ingsw.client.bootstrap.JavaFXApp
 */
package it.polimi.ingsw.client.view.gui;
