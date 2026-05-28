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
 * <p>{@link ConnectionId} is the primary key. Nicknames are
 * per-connection labels and not globally unique: the same nickname can
 * be registered to several connections at once (different rooms /
 * devices). Per-room uniqueness is enforced upstream by
 * {@link GameRoomContext#attachPlayer(String)}.
 *
 * <p>Lookups by nickname must disambiguate by room — see
 * {@link #getSinkInRoom(String, RoomId)}.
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
            // No global "nickname already in use" check: see the class
            // javadoc — two devices may legitimately register as the
            // same nickname at the same time.
            ConnectionEntry entry = new ConnectionEntry(connectionId, normalizedNickname, sink, transportType);
            byConnectionId.put(connectionId, entry);
            if (normalizedNickname != null) {
                byNickname.computeIfAbsent(normalizedNickname, k -> new HashSet<>())
                        .add(connectionId);
            }
        }
    }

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

    public Optional<RoomId> getZombieRoomFor(String nickname) {
        String normalized = normalizeOptionalNickname(nickname);
        if (normalized == null) return Optional.empty();
        synchronized (this) {
            return Optional.ofNullable(zombieRooms.get(normalized));
        }
    }

    public void clearZombieRoom(String nickname) {
        String normalized = normalizeOptionalNickname(nickname);
        if (normalized == null) return;
        synchronized (this) {
            zombieRooms.remove(normalized);
        }
    }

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
            // No "nickname already in use" check, mirroring register(): the
            // multi-map allows multiple connections per nickname.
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
     * Used by {@code ServerLobbyEventBroadcaster} to scope lobby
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

    private static <K, V> void removeFromMultiMap(Map<K, Set<V>> map, K key, V value) {
        Set<V> bucket = map.get(key);
        if (bucket == null) return;
        bucket.remove(value);
        if (bucket.isEmpty()) map.remove(key);
    }

    private static String requireNickname(String nickname) {
        return IdentityNormalizer.normalizeNickname(nickname);
    }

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