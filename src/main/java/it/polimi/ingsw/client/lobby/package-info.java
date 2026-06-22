/**
 * Client-side lobby state and commands — the counterpart to
 * {@link it.polimi.ingsw.server.lobby}.
 *
 * <p>{@link it.polimi.ingsw.client.lobby.ClientLobbyModel} is the
 * observable container for everything the lobby UI needs: the list of open
 * rooms, the room the player is currently in (if any), ready/host flags,
 * and any pending lobby error message. Every mutator notifies registered
 * {@code ModelListener}s so the view layer can re-render.
 *
 * <p>{@link it.polimi.ingsw.client.lobby.ClientLobbyController} is the
 * UI-agnostic command contract (create/join/leave/ready/start/reconnect/
 * refresh); {@link it.polimi.ingsw.client.lobby.DefaultClientLobbyController}
 * implements it by forwarding requests to the server through the
 * {@code VirtualServer}. {@link it.polimi.ingsw.client.lobby.ClientLobbyEventApplier}
 * is the adapter that translates inbound lobby
 * {@code NetworkResponse}s (room created/updated/closed, joined/left,
 * ready-changed, started, connection-ready) into mutations on
 * {@link it.polimi.ingsw.client.lobby.ClientLobbyModel}.
 *
 * <p>Both CLI and GUI front ends share this model/controller pair; only the
 * rendering in {@link it.polimi.ingsw.client.view} differs.
 * <h2>Why three classes instead of one</h2>
 * The model/controller/applier split separates the three directions data can
 * move: {@code ClientLobbyController} only sends requests out,
 * {@code ClientLobbyEventApplier} only applies inbound events to the model,
 * and {@code ClientLobbyModel} only holds state and notifies listeners.
 * Neither the controller nor the applier ever touches the other directly.
 * This makes the applier independently testable — feed it synthetic
 * {@code NetworkResponse}s and assert on the resulting model state, with no
 * {@code VirtualServer} or transport involved — and lets both CLI and GUI share
 * all three without either front end needing to know how the other renders.
 *
 * <p><img src="doc-files/client-lobby.svg" alt="client.lobby stack" style="width:100%;">
 *
 * @see it.polimi.ingsw.shared.lobby
 * @see it.polimi.ingsw.server.lobby
 */
package it.polimi.ingsw.client.lobby;
