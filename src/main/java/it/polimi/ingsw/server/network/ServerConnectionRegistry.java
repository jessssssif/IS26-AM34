package it.polimi.ingsw.server.network;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Registry for active connections, nicknames, and room bindings.
 *
 * <p>{@link ConnectionId} is the primary key. A nickname is globally
 * unique among active connections: {@link #register} and
 * {@link #bindNickname} reject a nickname already in use, so the server
 * guarantees uniqueness when accepting a player. A nickname is freed by
 * {@link #unregister}, which lets a player reconnect with the same name.
 */
public class ServerConnectionRegistry {

    private final Map<ConnectionId, ConnectionEntry> byConnectionId = new HashMap<>();
    private final Map<String, Set<ConnectionId>> byNickname = new HashMap<>();
    private final Map<RoomId, Set<ConnectionId>> byRoomId = new HashMap<>();

    /**
     * Maps a canonical nickname to the RoomId it was disconnected from.
     * This allows a re-connecting client to re-bind to an ongoing match
     * even after the previous ConnectionId has been wiped.
     */
    private final Map<String, RoomId> zombieRooms = new HashMap<>();

    public ServerConnectionRegistry() {
    }

    /**
     * Registers a new connection, optionally with an already-known
     * nickname (TCP sessions are registered before a nickname is bound —
     * see {@code TcpServerTransport}; RMI registers nickname and connection
     * together).
     *
     * <p>Every mutator in this class uses coarse {@code synchronized(this)}
     * locking — appropriate at this project's scale because contention is
     * dominated by network I/O latency, not by the size of the locked
     * region (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;7.4).
     * {@code nickname} is normalised via
     * {@link IdentityNormalizer#normalizeOptionalNickname} before any map
     * lookup.
     *
     * @param connectionId  new connection's id; must not already be registered
     * @param nickname      nickname to bind immediately, or {@code null} to
     *                       leave unbound (bound later via {@link #bindNickname})
     * @param sink          event sink for pushing {@link it.polimi.ingsw.shared.protocol.NetworkEvent}s
     *                       to this connection
     * @param transportType TCP or RMI, recorded for diagnostics
     * @throws IllegalArgumentException if {@code connectionId}, {@code sink},
     *         or {@code transportType} is {@code null}; if
     *         {@code connectionId} is already registered; or if
     *         {@code nickname} (normalised) is already in use by another
     *         connection
     */
    public void register(
            ConnectionId connectionId,
            String nickname,
            ClientEventSink sink,
            TransportType transportType
    ) {
        if (connectionId == null || sink == null || transportType == null) {
            throw new IllegalArgumentException("connectionId, sink and transportType are required");
        }
        synchronized (this) {
            if (byConnectionId.containsKey(connectionId)) {
                throw new IllegalArgumentException("Connection already registered: " + connectionId.value());
            }
            String normalizedNickname = normalizeOptionalNickname(nickname);
            if (normalizedNickname != null && byNickname.containsKey(normalizedNickname)) {
                throw new IllegalArgumentException("Nickname already in use: " + nickname);
            }
            ConnectionEntry entry = new ConnectionEntry(connectionId, normalizedNickname, sink, transportType);
            byConnectionId.put(connectionId, entry);
            if (normalizedNickname != null) {
                byNickname.computeIfAbsent(normalizedNickname, k -> new HashSet<>())
                        .add(connectionId);
            }
        }
    }

    /**
     * Removes a connection entirely: drops it from {@code byConnectionId},
     * {@code byNickname}, and {@code byRoomId}. Idempotent — unregistering
     * an unknown or already-removed {@code connectionId} is a silent no-op.
     *
     * <p>As part of the FA4 resilience flow: if the connection had both a
     * nickname and a room bound, that (nickname &rarr; roomId) pair is
     * recorded in {@link #zombieRooms} so a later reconnect under the same
     * nickname can find its way back via {@link #getZombieRoomFor}.
     * Removing a connection with no room bound (e.g. a lobby-only
     * connection) does not create a zombie entry.
     *
     * <p>Frees the nickname for re-registration: a new connection may
     * {@link #register} or {@link #bindNickname} with the same nickname
     * once this returns.
     *
     * @param connectionId connection to remove, or {@code null} (no-op)
     */
    public void unregister(ConnectionId connectionId) {
        if (connectionId == null) {
            return;
        }
        synchronized (this) {
            ConnectionEntry entry = byConnectionId.remove(connectionId);
            if (entry == null) {
                return;
            }
            if (entry.nickname != null) {
                removeFromMultiMap(byNickname, entry.nickname, connectionId);
                // FA4: If the player was in a room, store it as a zombie
                // so they can reconnect.
                if (entry.roomId != null) {
                    zombieRooms.put(entry.nickname, entry.roomId);
                }
            }
            if (entry.roomId != null) {
                removeFromMultiMap(byRoomId, entry.roomId, connectionId);
            }
        }
    }

    /**
     * Looks up the room a (now-disconnected) player was last bound to, for
     * the FA4 reconnect flow.
     *
     * @param nickname nickname to look up; normalised before use
     * @return the zombie room id, or {@link Optional#empty()} if
     *         {@code nickname} is blank/{@code null} or has no zombie entry
     */
    public Optional<RoomId> getZombieRoomFor(String nickname) {
        String normalized = normalizeOptionalNickname(nickname);
        if (normalized == null) return Optional.empty();
        synchronized (this) {
            return Optional.ofNullable(zombieRooms.get(normalized));
        }
    }

    /**
     * Removes {@code nickname}'s zombie-room marker, if any. Called once a
     * reconnect succeeds, or when the marker is found to be stale (the room
     * no longer exists) and the player is told their previous match ended.
     * No-op if {@code nickname} is blank/{@code null} or has no marker.
     *
     * @param nickname nickname whose marker to clear; normalised before use
     */
    public void clearZombieRoom(String nickname) {
        String normalized = normalizeOptionalNickname(nickname);
        if (normalized == null) return;
        synchronized (this) {
            zombieRooms.remove(normalized);
        }
    }

    /**
     * Binds (or rebinds) {@code connectionId}'s nickname to
     * {@code nickname} (normalised). This is how a TCP connection — accepted
     * with no nickname — gets one assigned from its first request (see
     * {@code TcpServerTransport.resolveNickname}).
     *
     * <p>Idempotent: if the connection's current nickname already equals
     * the normalised target, this returns immediately without touching the
     * maps.
     *
     * @param connectionId connection to (re)bind
     * @param nickname     nickname to bind; normalised before use
     * @throws IllegalArgumentException if {@code connectionId} is not
     *         registered, or if the normalised nickname is already in use
     *         by a different connection
     */
    public void bindNickname(ConnectionId connectionId, String nickname) {
        String normalizedNickname = requireNickname(nickname);
        synchronized (this) {
            ConnectionEntry entry = byConnectionId.get(connectionId);
            if (entry == null) {
                throw new IllegalArgumentException("Unknown connection: " + connectionId.value());
            }
            String oldNickname = entry.nickname;
            if (oldNickname != null && oldNickname.equals(normalizedNickname)) {
                return; // idempotent: nothing to do
            }
            if (byNickname.containsKey(normalizedNickname)) {
                throw new IllegalArgumentException("Nickname already in use: " + nickname);
            }
            if (oldNickname != null) {
                removeFromMultiMap(byNickname, oldNickname, connectionId);
            }
            entry.nickname = normalizedNickname;
            byNickname.computeIfAbsent(normalizedNickname, k -> new HashSet<>())
                    .add(connectionId);
        }
    }

    /**
     * Binds a connection to a room. Replaces the previous binding if
     * the connection was already in another room.
     *
     * @param connectionId connection to bind
     * @param roomId       room to bind it to
     * @throws IllegalArgumentException if either argument is {@code null},
     *         or if {@code connectionId} is not registered
     */
    public void bindRoom(ConnectionId connectionId, RoomId roomId) {
        if (connectionId == null) throw new IllegalArgumentException("connectionId cannot be null");
        if (roomId == null) throw new IllegalArgumentException("roomId cannot be null");
        synchronized (this) {
            ConnectionEntry entry = byConnectionId.get(connectionId);
            if (entry == null) {
                throw new IllegalArgumentException("Unknown connection: " + connectionId.value());
            }
            if (entry.roomId != null && !entry.roomId.equals(roomId)) {
                removeFromMultiMap(byRoomId, entry.roomId, connectionId);
            }
            entry.roomId = roomId;
            byRoomId.computeIfAbsent(roomId, k -> new HashSet<>()).add(connectionId);
        }
    }

    /**
     * Clears {@code connectionId}'s room binding, but only if it is
     * currently bound to exactly {@code roomId} — a no-op if the connection
     * is unknown, has no room bound, or is bound to a different room. Used
     * by {@code dispatchLobby}'s {@code LEAVE_ROOM} handling after
     * {@link it.polimi.ingsw.shared.lobby.LobbyService#leaveRoom} succeeds.
     *
     * @param connectionId connection to unbind, or {@code null} (no-op)
     * @param roomId       the room it is expected to be bound to, or
     *                      {@code null} (no-op)
     */
    public void unbindRoom(ConnectionId connectionId, RoomId roomId) {
        if (connectionId == null || roomId == null) return;
        synchronized (this) {
            ConnectionEntry entry = byConnectionId.get(connectionId);
            if (entry == null || entry.roomId == null || !entry.roomId.equals(roomId)) {
                return;
            }
            removeFromMultiMap(byRoomId, roomId, connectionId);
            entry.roomId = null;
        }
    }

    /**
     * Releases every connection bound to the given room back to the lobby.
     * Called when a room is closed so its members stop being bound to a dead
     * room — otherwise they would no longer match lobby broadcasts (nor even
     * their own subsequent create/join events).
     */
    public void unbindAllFromRoom(RoomId roomId) {
        if (roomId == null) return;
        synchronized (this) {
            Set<ConnectionId> ids = byRoomId.remove(roomId);
            if (ids == null) return;
            for (ConnectionId id : ids) {
                ConnectionEntry entry = byConnectionId.get(id);
                if (entry != null && roomId.equals(entry.roomId)) {
                    entry.roomId = null;
                }
            }
        }
    }

    /**
     * @param connectionId connection to look up
     * @return the connection's bound nickname, or {@link Optional#empty()}
     *         if {@code connectionId} is unknown or has no nickname bound yet
     */
    public Optional<String> getNickname(ConnectionId connectionId) {
        synchronized (this) {
            ConnectionEntry entry = byConnectionId.get(connectionId);
            return entry == null ? Optional.empty() : Optional.ofNullable(entry.nickname);
        }
    }

    /**
     * Returns the room (if any) currently associated with this
     * connection. Used by the disconnect handler to figure out
     * which room a dying connection was sitting in.
     */
    public Optional<RoomId> getRoomOf(ConnectionId connectionId) {
        synchronized (this) {
            ConnectionEntry entry = byConnectionId.get(connectionId);
            return entry == null ? Optional.empty() : Optional.ofNullable(entry.roomId);
        }
    }

    /**
     * Returns the set of connection ids currently registered under
     * the given nickname. Returns an empty set if the nickname is not
     * registered.
     */
    public Set<ConnectionId> getConnectionIds(String nickname) {
        String normalizedNickname = normalizeOptionalNickname(nickname);
        if (normalizedNickname == null) return Set.of();
        synchronized (this) {
            Set<ConnectionId> ids = byNickname.get(normalizedNickname);
            return ids == null ? Set.of() : Set.copyOf(ids);
        }
    }

    /** Returns the sink for a specific connection, by id (no nickname disambiguation needed). */
    public Optional<ClientEventSink> getSink(ConnectionId connectionId) {
        if (connectionId == null) return Optional.empty();
        synchronized (this) {
            ConnectionEntry entry = byConnectionId.get(connectionId);
            return entry == null ? Optional.empty() : Optional.of(entry.sink);
        }
    }

    /**
     * Returns the sink for the connection registered under the given
     * nickname <em>inside the given room</em>. The combination
     * (nickname, roomId) is unique because of
     * {@link GameRoomContext#attachPlayer}.
     */
    public Optional<ClientEventSink> getSinkInRoom(String nickname, RoomId roomId) {
        String normalizedNickname = normalizeOptionalNickname(nickname);
        if (normalizedNickname == null || roomId == null) return Optional.empty();
        synchronized (this) {
            Set<ConnectionId> ids = byNickname.get(normalizedNickname);
            if (ids == null) return Optional.empty();
            for (ConnectionId id : ids) {
                ConnectionEntry entry = byConnectionId.get(id);
                if (entry != null && roomId.equals(entry.roomId)) {
                    return Optional.of(entry.sink);
                }
            }
            return Optional.empty();
        }
    }

    /** Returns the sinks for every connection currently bound to the given room. */
    public List<ClientEventSink> getRoomSinks(RoomId roomId) {
        if (roomId == null) return List.of();
        synchronized (this) {
            Set<ConnectionId> ids = byRoomId.get(roomId);
            if (ids == null || ids.isEmpty()) return List.of();
            List<ClientEventSink> sinks = new ArrayList<>(ids.size());
            for (ConnectionId id : ids) {
                ConnectionEntry entry = byConnectionId.get(id);
                if (entry != null) sinks.add(entry.sink);
            }
            return sinks;
        }
    }

    /**
     * Returns the sinks of every connection that is either in the
     * global lobby (no roomId bound) or bound to the given room.
     * Used by {@code LobbyBroadcaster} to scope lobby
     * events: clients sitting in *other* rooms (e.g. mid-match) must
     * not receive lobby chatter from rooms they are not in.
     */
    public List<ClientEventSink> getLobbyAndRoomSinks(RoomId roomId) {
        synchronized (this) {
            List<ClientEventSink> sinks = new ArrayList<>();
            for (ConnectionEntry entry : byConnectionId.values()) {
                if (entry.roomId == null || entry.roomId.equals(roomId)) {
                    sinks.add(entry.sink);
                }
            }
            return sinks;
        }
    }

    // ── helpers ───────────────────────────────────────────────────────

    /**
     * Removes {@code value} from the set stored under {@code key}, and
     * removes {@code key} entirely if its set becomes empty — keeps
     * {@link #byNickname}/{@link #byRoomId} from accumulating empty-set
     * entries for nicknames/rooms nobody is bound to anymore. No-op if
     * {@code key} has no entry.
     */
    private static <K, V> void removeFromMultiMap(Map<K, Set<V>> map, K key, V value) {
        Set<V> bucket = map.get(key);
        if (bucket == null) return;
        bucket.remove(value);
        if (bucket.isEmpty()) map.remove(key);
    }

    /**
     * @return {@code nickname} normalised via
     *         {@link IdentityNormalizer#normalizeNickname}
     * @throws IllegalArgumentException (propagated from
     *         {@code normalizeNickname}) if {@code nickname} is
     *         {@code null} or blank
     */
    private static String requireNickname(String nickname) {
        return IdentityNormalizer.normalizeNickname(nickname);
    }

    /**
     * @return {@code nickname} normalised via
     *         {@link IdentityNormalizer#normalizeOptionalNickname}, or
     *         {@code null} if {@code nickname} is {@code null}/blank
     */
    private static String normalizeOptionalNickname(String nickname) {
        return IdentityNormalizer.normalizeOptionalNickname(nickname);
    }

    private static final class ConnectionEntry {
        // Read by debug helpers + assertions (sites IntelliJ can't see).
        @SuppressWarnings({"unused", "FieldCanBeLocal"})
        private final ConnectionId connectionId;
        private String nickname;
        private final ClientEventSink sink;
        @SuppressWarnings({"unused", "FieldCanBeLocal"})
        private final TransportType transportType;
        private RoomId roomId;

        private ConnectionEntry(
                ConnectionId connectionId,
                String nickname,
                ClientEventSink sink,
                TransportType transportType
        ) {
            this.connectionId = connectionId;
            this.nickname = nickname;
            this.sink = sink;
            this.transportType = transportType;
        }
    }
}