/**
 * Client process and UI entry points: launch-argument parsing and
 * dependency wiring for both the CLI and JavaFX front ends.
 *
 * <p>{@link it.polimi.ingsw.client.bootstrap.ClientMain} is the CLI entry
 * point: it parses {@code --cli}/{@code --gui}, {@code --tcp}/{@code --rmi},
 * {@code --host}, {@code --port}, and {@code --nickname}, builds the
 * transport ({@code TcpClientTransport} or {@code RmiClientTransport}) and
 * the {@code VirtualServer}, composes the
 * {@link it.polimi.ingsw.client.lobby} and
 * {@link it.polimi.ingsw.client.match} model/controller/applier triples, and
 * either drives the CLI command loop via
 * {@link it.polimi.ingsw.client.view.cli.CliCommandRouter} or hands off to
 * {@link it.polimi.ingsw.client.bootstrap.JavaFXApp}.
 *
 * <p>{@link it.polimi.ingsw.client.bootstrap.JavaFXApp} is the JavaFX entry
 * point ({@code extends Application}): it hosts the primary {@code Stage}
 * and exposes the static scene-switching helpers used by
 * {@link it.polimi.ingsw.client.view.gui.controller}. It parses the same
 * launch arguments as {@code ClientMain} and forwards them to the
 * connection scene so the player lands on a pre-filled form. After a
 * successful connection, it wires a
 * {@link it.polimi.ingsw.client.view.GuiClientView} as a model listener on
 * both the lobby and match models so scenes follow model state.
 * <h2>One wiring, two front ends</h2>
 * {@code ClientMain} and {@code JavaFXApp} both end at the same place: a
 * connected {@code VirtualServer}, a
 * {@link it.polimi.ingsw.client.lobby.ClientLobbyModel}/{@code Controller}/
 * {@code EventApplier} triple, and the matching
 * {@link it.polimi.ingsw.client.match} triple, registered on the
 * {@link it.polimi.ingsw.client.transport.ClientEventRouter}. The only thing
 * that differs between the CLI and GUI launches is which
 * {@link it.polimi.ingsw.client.view.ClientView} implementation is attached
 * as a {@code ModelListener} to those models afterwards — every other object
 * in the graph is shared code. Adding a third front end (e.g. a headless test
 * harness) means writing one more {@code ClientView}, not re-wiring the
 * model/controller layer.
 *
 * @see it.polimi.ingsw.client.lobby
 * @see it.polimi.ingsw.client.match
 * @see it.polimi.ingsw.client.view
 */
package it.polimi.ingsw.client.bootstrap;
