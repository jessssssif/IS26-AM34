package it.polimi.ingsw.server.network;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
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
 */
public class ServerConnectionRegistry {

    private final Map<ConnectionId, ConnectionEntry> byConnectionId = new HashMap<>();
    private final Map<String, ConnectionId> byNickname = new HashMap<>();
    private final Map<RoomId, Set<String>> roomMembers = new HashMap<>();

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
            if (normalizedNickname != null && byNickname.containsKey(normalizedNickname)) {
                throw new IllegalArgumentException("Nickname already in use: " + normalizedNickname);
            }
            ConnectionEntry entry = new ConnectionEntry(connectionId, normalizedNickname, sink, transportType);
            byConnectionId.put(connectionId, entry);
            if (normalizedNickname != null) {
                byNickname.put(normalizedNickname, connectionId);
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
                byNickname.remove(entry.nickname, connectionId);
                if (entry.roomId != null) {
                    removeFromRoom(entry.nickname, entry.roomId);
                }
            }
        }
    }

    public void bindNickname(ConnectionId connectionId, String nickname) {
        String normalizedNickname = requireNickname(nickname);
        synchronized (this) {
            ConnectionEntry entry = byConnectionId.get(connectionId);
            if (entry == null) {
                throw new IllegalArgumentException("Unknown connection: " + connectionId.value());
            }
            ConnectionId existing = byNickname.get(normalizedNickname);
            if (existing != null && !existing.equals(connectionId)) {
                throw new IllegalArgumentException("Nickname already in use: " + normalizedNickname);
            }

            String oldNickname = entry.nickname;
            if (oldNickname != null) {
                byNickname.remove(oldNickname, connectionId);
            }

            entry.nickname = normalizedNickname;
            byNickname.put(normalizedNickname, connectionId);

            if (entry.roomId != null) {
                if (oldNickname != null) {
                    removeFromRoom(oldNickname, entry.roomId);
                }
                roomMembers.computeIfAbsent(entry.roomId, unused -> new HashSet<>()).add(normalizedNickname);
            }
        }
    }

    public void bindRoom(String nickname, RoomId roomId) {
        String normalizedNickname = requireNickname(nickname);
        if (roomId == null) {
            throw new IllegalArgumentException("roomId cannot be null");
        }
        synchronized (this) {
            ConnectionId connectionId = byNickname.get(normalizedNickname);
            if (connectionId == null) {
                throw new IllegalArgumentException("Unknown nickname: " + normalizedNickname);
            }
            ConnectionEntry entry = byConnectionId.get(connectionId);
            if (entry == null) {
                throw new IllegalStateException("Connection not found for nickname: " + normalizedNickname);
            }

            if (entry.roomId != null && !entry.roomId.equals(roomId)) {
                removeFromRoom(normalizedNickname, entry.roomId);
            }
            entry.roomId = roomId;
            roomMembers.computeIfAbsent(roomId, unused -> new HashSet<>()).add(normalizedNickname);
        }
    }

    public void unbindRoom(String nickname, RoomId roomId) {
        String normalizedNickname = requireNickname(nickname);
        if (roomId == null) {
            return;
        }
        synchronized (this) {
            ConnectionId connectionId = byNickname.get(normalizedNickname);
            if (connectionId == null) {
                return;
            }
            ConnectionEntry entry = byConnectionId.get(connectionId);
            if (entry == null || entry.roomId == null || !entry.roomId.equals(roomId)) {
                return;
            }
            removeFromRoom(normalizedNickname, roomId);
            entry.roomId = null;
        }
    }

    public Optional<String> getNickname(ConnectionId connectionId) {
        synchronized (this) {
            ConnectionEntry entry = byConnectionId.get(connectionId);
            return entry == null ? Optional.empty() : Optional.ofNullable(entry.nickname);
        }
    }

    public Optional<ConnectionId> getConnectionId(String nickname) {
        String normalizedNickname = normalizeOptionalNickname(nickname);
        if (normalizedNickname == null) {
            return Optional.empty();
        }
        synchronized (this) {
            return Optional.ofNullable(byNickname.get(normalizedNickname));
        }
    }

    public Optional<ClientEventSink> getSink(String nickname) {
        String normalizedNickname = normalizeOptionalNickname(nickname);
        if (normalizedNickname == null) {
            return Optional.empty();
        }
        synchronized (this) {
            ConnectionId connectionId = byNickname.get(normalizedNickname);
            if (connectionId == null) {
                return Optional.empty();
            }
            ConnectionEntry entry = byConnectionId.get(connectionId);
            return entry == null ? Optional.empty() : Optional.of(entry.sink);
        }
    }

    public List<ClientEventSink> getRoomSinks(RoomId roomId) {
        synchronized (this) {
            Set<String> nicknames = roomMembers.get(roomId);
            if (nicknames == null || nicknames.isEmpty()) {
                return List.of();
            }
            List<ClientEventSink> sinks = new ArrayList<>();
            for (String nickname : nicknames) {
                getSink(nickname).ifPresent(sinks::add);
            }
            return sinks;
        }
    }

    public List<ClientEventSink> getAllSinks() {
        synchronized (this) {
            List<ClientEventSink> sinks = new ArrayList<>();
            for (ConnectionEntry entry : byConnectionId.values()) {
                sinks.add(entry.sink);
            }
            return sinks;
        }
    }

    private void removeFromRoom(String nickname, RoomId roomId) {
        Set<String> members = roomMembers.get(roomId);
        if (members == null) {
            return;
        }
        members.remove(nickname);
        if (members.isEmpty()) {
            roomMembers.remove(roomId);
        }
    }

    private static String requireNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            throw new IllegalArgumentException("nickname cannot be blank");
        }
        return nickname;
    }

    private static String normalizeOptionalNickname(String nickname) {
        if (nickname == null) {
            return null;
        }
        if (nickname.isBlank()) {
            throw new IllegalArgumentException("nickname cannot be blank");
        }
        return nickname;
    }

    private static final class ConnectionEntry {
        private final ConnectionId connectionId;
        private String nickname;
        private final ClientEventSink sink;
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
