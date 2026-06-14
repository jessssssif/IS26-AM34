/**
 * Text-based CLI client view support: input parsing and ANSI-colour output
 * helpers used by {@link it.polimi.ingsw.client.view.CliClientView}.
 *
 * <p>{@link it.polimi.ingsw.client.view.cli.CliCommandRouter} is the
 * CLI-only adapter from raw input lines to controller calls. It bridges the
 * textual interface and the UI-agnostic
 * {@link it.polimi.ingsw.client.lobby.ClientLobbyController} /
 * {@link it.polimi.ingsw.client.match.ClientMatchController}: it parses
 * commands such as {@code create}, {@code join}, {@code ready}, {@code pick},
 * {@code place}, and {@code show}, validating arguments and reporting
 * user-readable errors via {@link it.polimi.ingsw.client.observer.InfoListener}.
 * The router never renders the model itself — rendering is driven by the
 * Observer-based {@link it.polimi.ingsw.client.view.ClientView}. JavaFX
 * scenes bypass this class entirely and call the controllers directly.
 *
 * <p>{@link it.polimi.ingsw.client.view.cli.Printer} is a stateless ANSI
 * colour/formatting helper: banners, emphasis, hints, player-colour tags,
 * and icons used throughout {@code CliClientView}'s rendering. It is a
 * static utility outside the MVC graph — nothing observes it and nothing
 * mutates it.
 *
 * <h2>Why a separate router from the view</h2>
 * {@code CliCommandRouter} and {@code CliClientView} face opposite
 * directions of the same MVC loop: the router turns typed text into
 * controller calls (input), the view turns model state into text (output).
 * Splitting them means the JavaFX front end can reuse the controllers the
 * router calls into without reusing any text parsing — JavaFX widgets call
 * {@link it.polimi.ingsw.client.lobby.ClientLobbyController}/
 * {@link it.polimi.ingsw.client.match.ClientMatchController} directly, the
 * same interfaces {@code CliCommandRouter} calls, but supply arguments from
 * widget state instead of parsed strings. Only the CLI needs a "parse a
 * command line into a method call" layer at all.
 *
 * @see it.polimi.ingsw.client.view.CliClientView
 * @see it.polimi.ingsw.client.lobby.ClientLobbyController
 * @see it.polimi.ingsw.client.match.ClientMatchController
 */
package it.polimi.ingsw.client.view.cli;
