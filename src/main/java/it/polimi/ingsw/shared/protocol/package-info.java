/**
 * Transport-agnostic wire-format primitives shared by every client and the
 * server: request/event envelopes, identifiers, the catalogue of legal
 * verbs, and the identity-normalisation rules that make nicknames and room
 * ids case-insensitive.
 *
 * <p>The two envelope records are the only shapes that ever cross the wire:
 * {@link it.polimi.ingsw.shared.protocol.NetworkRequest} carries
 * {@code (action, nickname, roomId, payload)} from a client to the server,
 * and {@link it.polimi.ingsw.shared.protocol.NetworkResponse} carries
 * {@code (eventType, recipientNickname, roomId, payload)} back. Both
 * transports (TCP and RMI) encode and decode the same two records — the
 * format never depends on which transport is in use. The {@code payload}
 * map carries only action-specific data; identity fields ({@code nickname},
 * {@code roomId}) live solely on the envelope and are never duplicated
 * inside it.
 *
 * <p>{@link it.polimi.ingsw.shared.protocol.Action} is the single source of
 * truth for every legal client &rarr; server verb. Each constant declares a
 * {@link it.polimi.ingsw.shared.protocol.Action.Scope} (LOBBY or MATCH,
 * controlling which server-side service handles it), whether the envelope
 * must carry a {@link it.polimi.ingsw.shared.protocol.RoomId}, and the
 * payload keys the verb cannot do without. Clients build requests with
 * {@link it.polimi.ingsw.shared.protocol.Action#wire()}; the server parses
 * them back with {@link it.polimi.ingsw.shared.protocol.Action#fromWire(String)}
 * and validates the envelope with
 * {@link it.polimi.ingsw.shared.protocol.Action#validate(it.polimi.ingsw.shared.protocol.NetworkRequest)}.
 * Adding a new verb means editing this one enum; both sides stay in sync by
 * construction.
 *
 * <p>{@link it.polimi.ingsw.shared.protocol.RoomId} and
 * {@link it.polimi.ingsw.shared.protocol.ConnectionId} are the identifiers
 * used throughout the stack: {@code RoomId}'s canonical constructor
 * normalises through
 * {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer#normalizeRoomId(String)}
 * so {@code "R-1"} and {@code "r-1"} compare equal, while
 * {@code ConnectionId} is an opaque per-connection token assigned by the
 * server transport. {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer}
 * is the single place where the case-insensitive, whitespace-trimmed rules
 * for nicknames and room ids are defined; it is invoked by
 * {@code RoomId}'s constructor, by
 * {@link it.polimi.ingsw.server.network.ServerConnectionRegistry}, by
 * {@link it.polimi.ingsw.server.network.GameRoomContext}, and by
 * {@link it.polimi.ingsw.client.middleware.VirtualServerImpl#connect} on the
 * client side. {@link it.polimi.ingsw.shared.protocol.TransportType}
 * distinguishes TCP from RMI connections in the connection registry.
 *
 * <p>{@link it.polimi.ingsw.shared.protocol.ClientEventSink} is the generic
 * "push one event to one client endpoint" contract implemented by both
 * transports' per-connection session objects, and
 * {@link it.polimi.ingsw.shared.protocol.VirtualServer} is the client-side
 * facade interface — one method per {@code Action} — implemented by
 * {@link it.polimi.ingsw.client.middleware.VirtualServerImpl}.
 * <h2>Typed envelope, untyped payload</h2>
 * {@code NetworkRequest}/{@code NetworkResponse} are deliberately asymmetric:
 * the envelope fields (action/eventType, nickname/recipientNickname, roomId)
 * are strongly typed because every layer — routing, identity normalisation,
 * connection lookup — needs them, while {@code payload} is a plain
 * {@code Map<String, Object>} because its shape differs for every
 * {@code Action}/event type and a new one shouldn't require a new record
 * class. {@link it.polimi.ingsw.shared.protocol.Action#validate(it.polimi.ingsw.shared.protocol.NetworkRequest)}
 * is the substitute for the compile-time typing the payload doesn't have: it
 * is called once, at the {@code ServerRequestRouter} boundary for both
 * transports, so a malformed request (missing {@code roomId}, missing a
 * required payload key) is rejected with an {@code Optional<String>} error
 * before any lobby/match service code runs — those services can assume the
 * envelope they receive already satisfies its {@code Action}'s contract.
 *
 * <p><img src="doc-files/protocol.svg" alt="shared.protocol class relationships" style="width:100%;">
 *
 * @see it.polimi.ingsw.server.middleware.ServerRequestRouter
 * @see it.polimi.ingsw.client.middleware.VirtualServerImpl
 */
package it.polimi.ingsw.shared.protocol;
