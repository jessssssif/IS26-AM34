/**
 * RMI remote interfaces shared between the client stub and the server
 * skeleton, plus the server-side heartbeat scheduler that keeps RMI
 * connections honest.
 *
 * <p>{@link it.polimi.ingsw.shared.transport.rmi.RemoteServerApi} is the
 * entry point the client looks up in the RMI registry and calls into:
 * {@code registerClient}, {@code unregisterClient},
 * {@code submitLobbyRequest}, {@code submitRoomRequest},
 * {@code listOpenRoomIds} and {@code heartbeatPong}. It is implemented by
 * {@link it.polimi.ingsw.server.transport.rmi.RmiServerTransport}, which
 * decodes the incoming call into a
 * {@link it.polimi.ingsw.shared.protocol.NetworkRequest} and forwards it to
 * {@link it.polimi.ingsw.server.middleware.ServerRequestRouter} — the same
 * dispatcher the TCP transport uses.
 *
 * <p>{@link it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback} is
 * the mirror-image interface: the client exports an instance of it (see
 * {@link it.polimi.ingsw.client.transport.rmi.RmiClientTransport}) and
 * hands the stub to the server during {@code registerClient}, so the
 * server can push {@link it.polimi.ingsw.shared.protocol.NetworkEvent}s via
 * {@code onServerEvent} and PING requests via {@code onHeartbeatRequest}.
 *
 * <p>{@link it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager} runs
 * on the server and periodically calls {@code onHeartbeatRequest} on every
 * registered {@code RemoteClientCallback}; if a client's PONG
 * ({@code heartbeatPong}) is not recorded within {@code hb.timeout.ms}, the
 * manager invokes its configured timeout callback, which feeds into
 * {@link it.polimi.ingsw.server.network.ConnectionLifecycleHandler#onConnectionLost}
 * exactly like a TCP socket close. Both the ping interval and the timeout
 * are read from {@code config.properties} ({@code hb.ping.ms},
 * {@code hb.timeout.ms}) and gated by
 * {@link it.polimi.ingsw.shared.transport.HeartbeatPolicy}.
 *
 * <p>See {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1 for how this
 * heartbeat path converges with the TCP close-hook path on connection loss,
 * and &sect;9 for how a brand-new transport would plug into the same
 * dispatcher.
 *
 * @see it.polimi.ingsw.server.transport.rmi
 * @see it.polimi.ingsw.client.transport.rmi
 */
package it.polimi.ingsw.shared.transport.rmi;
