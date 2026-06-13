/**
 * JavaFX scene controllers and rendering/service helpers for the GUI
 * client. This is the largest GUI package — controllers per screen, plus
 * shared rendering and notification logic used by the game scene.
 *
 * <p><b>Scene controllers</b> (one per FXML screen, wired by
 * {@link it.polimi.ingsw.client.bootstrap.JavaFXApp}):
 * {@link it.polimi.ingsw.client.view.gui.controller.ConnectionSceneController}
 * (transport selection and connect),
 * {@link it.polimi.ingsw.client.view.gui.controller.LobbySceneController}
 * (open-room list, create/join),
 * {@link it.polimi.ingsw.client.view.gui.controller.RoomSceneController}
 * (room membership, ready/start),
 * {@link it.polimi.ingsw.client.view.gui.controller.CreateRoomDialogController}
 * (modal dialog for choosing the target player count),
 * {@link it.polimi.ingsw.client.view.gui.controller.ColorChoiceController}
 * (per-player color pick at game start),
 * {@link it.polimi.ingsw.client.view.gui.controller.GameSceneController}
 * (the main board screen — actions, turn prompts, suspension overlay), and
 * {@link it.polimi.ingsw.client.view.gui.controller.WinnerSceneController}
 * (final scores, leaderboard, and match-termination reason).
 *
 * <p><b>Rendering helpers</b>, used by {@code GameSceneController} to build
 * the board UI from {@link it.polimi.ingsw.shared.match.view} DTOs:
 * {@link it.polimi.ingsw.client.view.gui.controller.CardRowRenderer} (upper/
 * lower card rows), {@link it.polimi.ingsw.client.view.gui.controller.OfferTrackRenderer}
 * (offer-track tiles and totems), and
 * {@link it.polimi.ingsw.client.view.gui.controller.PlayerPanelRenderer}
 * (per-player side panels with resources and collected cards).
 *
 * <p><b>Services</b>:
 * {@link it.polimi.ingsw.client.view.gui.controller.GameNotificationService}
 * is a singleton router that delivers in-game info/error notifications to
 * the active {@code GameSceneController} (and silently drops them when no
 * game scene is registered), and
 * {@link it.polimi.ingsw.client.view.gui.controller.GameImageLoader} caches
 * and resolves card/icon images by name.
 *
 * @see it.polimi.ingsw.client.view.gui
 * @see it.polimi.ingsw.client.bootstrap.JavaFXApp
 * @see it.polimi.ingsw.client.match.ClientMatchModel
 */
package it.polimi.ingsw.client.view.gui.controller;
