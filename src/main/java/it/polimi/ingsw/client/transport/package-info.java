/**
 * Low-level client-side network transports: the connection contract and the
 * inbound event router. This is the client-side mirror of
 * {@link it.polimi.ingsw.server.transport}.
 *
 * <p>{@link it.polimi.ingsw.client.transport.ClientTransport} is the
 * contract every client transport implements: {@code connect}/
 * {@code disconnect}, {@code sendLobbyRequest}/{@code sendRoomRequest} for
 * outbound {@link it.polimi.ingsw.shared.protocol.NetworkRequest}s, and
 * {@code setEventSink} to register where inbound
 * {@link it.polimi.ingsw.shared.protocol.NetworkResponse}s should be pushed.
 * {@link it.polimi.ingsw.client.transport.tcp.TcpClientTransport} (TCP
 * sockets, line-delimited JSON) and
 * {@link it.polimi.ingsw.client.transport.rmi.RmiClientTransport} (RMI
 * bidirectional callbacks) are its two implementations; higher layers never
 * use this package directly — they go through
 * {@link it.polimi.ingsw.client.middleware.VirtualServerImpl}, which is where
 * envelope construction happens.
 *
 * <p>{@link it.polimi.ingsw.client.transport.ClientEventRouter} sits on the
 * receiving side: every {@code NetworkResponse} a transport receives is handed
 * to {@code dispatchEvent}, which classifies it by {@code eventType} and
 * routes it to the matching {@code *EventApplier} (lobby or match), which
 * in turn updates the local model so the view can re-render. Decoding goes
 * through Jackson's {@code ObjectMapper#convertValue} so the router never
 * branches on the payload's runtime type — records, maps, and primitives
 * all coerce uniformly.
 * <h2>Why decoding happens in the applier, not the router</h2>
 * {@code ClientEventRouter} dispatches purely on {@code eventType}; the
 * payload itself is decoded into whatever shape the matching
 * {@code *EventApplier} expects via {@code convertValue}, not by the router.
 * This mirrors the "typed envelope, untyped payload" design of
 * {@link it.polimi.ingsw.shared.protocol}: the router only needs to know
 * {@code eventType} &rarr; applier, while each applier — the one place that
 * actually knows the payload shape for its events — converts it to the
 * record or map it needs. Adding a new event type therefore never touches
 * the router's dispatch table beyond one new {@code case}.
 *
 * <p><img src="doc-files/routing.svg" alt="client.transport inbound event routing" style="width:100%;">
 *
 * @see it.polimi.ingsw.client.middleware
 * @see it.polimi.ingsw.server.transport
 */
package it.polimi.ingsw.client.transport;
