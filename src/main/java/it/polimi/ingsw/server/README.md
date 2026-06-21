# MESOS Server Module

Authoritative core: manages room lifecycle, handles concurrent client
connections via multiple transports, single source of truth for game
state.

## Sub-packages

- **`bootstrap`** — `ServerMain`, the composition root.
- **`transport`** — `ServerTransport` interface and TCP/RMI
  implementations under `transport/tcp` and `transport/rmi`. Pure I/O.
- **`middleware`** — `ServerRequestRouter` (single dispatch
  authority), `ServerExecutor` (shared thread pool).
- **`network`** — cross-cutting infrastructure: `ServerConnectionRegistry`,
  `ServerRoomDirectory`, `GameRoomContext`.
- **`lobby`** — `LobbyControllerImpl` and `ServerLobbyEventBroadcaster`.
- **`match`** — `ServerControllerRouter` (per-room dispatch with
  monitor), `ServerMatchEventBroadcaster` (server-side `VirtualView`),
  `GameEventAccumulator` (translates internal `EventHandler` events
  into `NetworkResponse`s).
- **`db`** — optional persistence of game results.
