# MESOS Server Module

Authoritative core: manages room lifecycle, handles concurrent client
connections via multiple transports, single source of truth for game
state.

## Sub-packages

- **`bootstrap`** — `ServerMain`, the composition root.
- **`transport`** — `ServerTransport` interface and TCP/RMI
  implementations under `transport/tcp` and `transport/rmi`. Pure I/O.
- **`middleware`** — `ServerRequestDispatcher` (single dispatch
  authority), `ServerExecutor` (shared thread pool), `CardStub`.
- **`network`** — cross-cutting infrastructure: `ServerConnectionRegistry`,
  `ServerRoomDirectory`, `GameRoomContext`.
- **`lobby`** — `LobbyServiceImpl` and `LobbyEventBroadcaster`.
- **`match`** — `RoomScopedServerController` (per-room dispatch with
  monitor), `MatchEventBroadcaster` (server-side `VirtualView`),
  `GameEventBroadcaster` (translates internal `EventHandler` events
  into `NetworkEvent`s).
- **`db`** — optional persistence of game results.
