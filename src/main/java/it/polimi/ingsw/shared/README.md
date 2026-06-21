# MESOS Shared Module

Types used by both client and server. No runtime logic — only contracts,
DTOs, wire formats.

## Sub-packages

- **`protocol`** — wire envelopes (`NetworkRequest`, `NetworkResponse`),
  identifiers (`RoomId`, `ConnectionId`, `TransportType`,
  `ClientEventSink`), `Action` enum (legal verbs catalogue),
  `IdentityNormalizer` (case-insensitive rules for nickname/roomId).
- **`middleware`** — `VirtualServer` interface.
- **`lobby`** / **`match`** — service interfaces and DTOs.
- **`transport`** — `tcp/TcpMessageCodec`, `rmi/{RemoteServerApi,
  RemoteClientCallback, RmiHeartbeatManager}`.
