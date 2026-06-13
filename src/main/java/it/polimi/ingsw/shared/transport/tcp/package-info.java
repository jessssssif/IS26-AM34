/**
 * The TCP wire-format codec shared by both the client and the server TCP
 * transports.
 *
 * <p>{@link it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec} converts
 * between the line-delimited JSON used on the socket and the two canonical
 * envelope records,
 * {@link it.polimi.ingsw.shared.protocol.NetworkRequest} and
 * {@link it.polimi.ingsw.shared.protocol.NetworkEvent}. It is instantiated
 * once and shared by
 * {@link it.polimi.ingsw.server.transport.tcp.TcpServerTransport} /
 * {@link it.polimi.ingsw.server.transport.tcp.TcpClientSession} on the
 * server side and by
 * {@link it.polimi.ingsw.client.transport.tcp.TcpClientTransport} on the
 * client side, so both ends agree byte-for-byte on the wire format.
 *
 * <p>{@code encodeRequest}/{@code decodeRequest} round-trip a
 * {@code NetworkRequest} as {@code {action, nickname, roomId, payload}}.
 * {@code decodeRequest} additionally tolerates a legacy
 * {@code {"command": ...}} shape, remapping a handful of historic command
 * names (e.g. {@code START_GAME} &rarr; {@code START_ROOM},
 * {@code SET_READY} &rarr; {@code MARK_READY}) onto current
 * {@link it.polimi.ingsw.shared.protocol.Action} verbs so older clients on
 * the wire still parse. {@code encodeEvent}/{@code decodeEvent} round-trip
 * a {@code NetworkEvent} as a flat JSON object —
 * {@code {"event": eventType, "recipient": ..., "roomId": ..., ...payload}}
 * — with the payload fields merged at the top level rather than nested
 * under a {@code payload} key, matching what the socket client expects.
 * {@link it.polimi.ingsw.shared.protocol.RoomId} values are accepted in
 * either their compact string form or their canonical
 * {@code {"value": "..."}} object form; both converge on the same
 * normalised {@code RoomId} via
 * {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer}.
 *
 * <p>See {@code docs/NETWORK_ARCHITECTURE.md} &sect;5 for the canonical
 * envelope shapes and &sect;4 for where this codec sits in the
 * request/response cycle.
 *
 * @see it.polimi.ingsw.server.transport.tcp
 * @see it.polimi.ingsw.client.transport.tcp
 */
package it.polimi.ingsw.shared.transport.tcp;
