# MESOS Network & Middleware Architecture

This document describes the layering of the MESOS networking stack — what
each class does, who it talks to, and how to find your way around the
package tree.

---

## 1. Architectural Pillars

1. **Transport agnosticism.** Game logic never sees a socket or an RMI
   stub. Both transports produce the same `NetworkRequest` envelopes for
   the server and consume the same `NetworkResponse` envelopes from it.
2. **Single-source dispatch.** The server has exactly one place where an
   action string (`PICK_CARD`, `MARK_READY`, …) is mapped to a domain
   call, and one place where payload fields are coerced to typed values.
   Both transports go through it: `server.middleware.ServerRequestRouter`.
3. **Symmetric client middleware.** The CLI and the GUI never construct
   an envelope by hand. They call typed methods on a `VirtualServer`; the
   transport-specific subclass writes the envelope. The methods called
   are identical for TCP and RMI.
4. **No payload duplicates.** Identity fields (`nickname`, `roomId`)
   live on the envelope and only on the envelope. The payload map
   carries action-specific data and nothing else.
5. **Case-insensitive identifiers.** Nicknames and room ids are
   normalised through `IdentityNormalizer` so `Alice` and `alice` are
   treated as the same player; `R-1` and `r-1` as the same room.

---

## 2. Naming Conventions

The codebase follows a strict suffix vocabulary so a class name tells
you its **role** and the **direction** of communication at a glance.

| Suffix             | Role                                                        | Examples                                                |
| ------------------ | ----------------------------------------------------------- | ------------------------------------------------------- |
| `*Transport`       | Low-level connection (socket / RMI stub)                    | `TcpClientTransport`, `RmiServerTransport`              |
| `*Server`          | **Client-side** facade that calls the server                | `VirtualServer`, `VirtualServerImpl`                    |
| `*Controller`      | **Server-side** facade for inbound commands, or coordinates a slice of the model | `LobbyController`, `LobbyControllerImpl`, `GameStateController`, `ClientMatchController` |
| `*Dispatcher`      | Routes inbound requests to the right handler                | `ServerRequestRouter`                                   |
| `*Router`          | Routes inbound events to the right applier                  | `ClientEventRouter`                                     |
| `*Broadcaster`     | **Server → clients** push surface (one-to-many)             | `ServerLobbyEventBroadcaster`, `ServerMatchEventBroadcaster` |
| `*EventApplier`    | **Client side**, applies incoming events to the local model | `ClientLobbyEventApplier`, `ClientMatchEventApplier`    |
| `*Listener`        | Internal model-level callback                               | `ModelListener`, `InfoListener`                         |

The pair `LobbyView` / `VirtualView` keep their canonical Networked-MVC
interface names. Their concrete server-side implementations follow the
`*Broadcaster` convention so the intent ("emit events to many clients")
is obvious from the class name.

---

## 3. Package Map

```text
it.polimi.ingsw
├── shared
│   ├── protocol     # NetworkRequest, NetworkResponse, RoomId, ConnectionId,
│   │                # TransportType, ClientEventSink, VirtualServer (interface),
│   │                # Action (enum of legal verbs),
│   │                # IdentityNormalizer (case-insensitive rules)
│   ├── lobby        # LobbyController + LobbyView (interfaces) and lobby DTOs
│   ├── match        # ServerControllerApi + VirtualView (interfaces) and match DTOs
│   │   └── view     #   Match-state view DTOs (CardView, PlayerSnapshotView, ...)
│   └── transport    # Wire-format definitions:
│       │            #   HeartbeatPolicy (on/off switch driven by config.properties)
│       ├── tcp      #   TcpMessageCodec
│       └── rmi      #   RemoteServerApi, RemoteClientCallback, RmiHeartbeatManager
│
├── client
│   ├── bootstrap    # ClientMain, JavaFXApp (JavaFX entry point)
│   ├── transport    # ClientTransport (interface), ClientEventRouter
│   │   ├── tcp      #   TcpClientTransport
│   │   └── rmi      #   RmiClientTransport
│   ├── middleware   # VirtualServerImpl (single concrete VirtualServer;
│   │                # the transport is injected by the bootstrap)
│   ├── observer     # ModelListener, InfoListener (observer callbacks for the view)
│   ├── lobby        # ClientLobbyController (interface),
│   │                # DefaultClientLobbyController, ClientLobbyModel,
│   │                # ClientLobbyEventApplier
│   ├── match        # ClientMatchController (interface),
│   │                # DefaultClientMatchController, ClientMatchModel,
│   │                # ClientMatchEventApplier, PlayerState
│   └── view         # CliClientView, GuiClientView, ClientView
│       ├── cli      #   CliCommandRouter, Printer
│       └── gui      #   GuiBackgroundExecutor
│           └── controller  #   JavaFX scene controllers (ConnectionSceneController,
│                           #   LobbySceneController, GameSceneController, ...)
│
├── server
│   ├── bootstrap    # ServerMain
│   ├── transport    # ServerTransport (interface)
│   │   ├── tcp      #   TcpServerTransport, TcpClientSession
│   │   └── rmi      #   RmiServerTransport
│   ├── middleware   # ServerRequestRouter, ServerExecutor
│   ├── network      # ServerConnectionRegistry, ServerRoomDirectory,
│   │                # GameRoomContext, ConnectionLifecycleHandler
│   │                # (cross-cutting infrastructure)
│   ├── lobby        # LobbyControllerImpl, ServerLobbyEventBroadcaster
│   ├── match        # ServerControllerRouter,
│   │                # ServerMatchEventBroadcaster, GameEventAccumulator
│   └── db           # ResultRepository + SQL/NoOp implementations
│
└── game             # Domain (model + phase controllers) — untouched
                     # by networking
```

---

## 4. Communication Flow

### 4.1 Client → Server (a request)

```text
View / CLI / GUI
      │   calls typed methods (e.g. server.pickCard(...))
      ▼
client.middleware.VirtualServerImpl
      │   builds a NetworkRequest envelope
      │   (using Action enum constants — never raw strings)
      ▼
client.transport.{tcp,rmi}.{Tcp,Rmi}ClientTransport
      │   writes the envelope to the wire
      ▼
─────────────────────────  network  ─────────────────────────
      │
      ▼
server.transport.{tcp,rmi}.{Tcp,Rmi}ServerTransport
      │   reads the envelope, resolves the nickname
      ▼
server.middleware.ServerRequestRouter
      │   1) parses the verb against the Action enum
      │      → unknown verb rejected with ERROR event
      │   2) validates required envelope/payload fields
      │      → missing field rejected with ERROR event
      │   3) submits to ServerExecutor (shared thread pool)
      │   4) dispatches to lobby or match service
      ▼
server.lobby.LobbyControllerImpl              (lobby actions)
      OR
server.match.ServerControllerRouter           (match actions)
      │   acquires per-room monitor and delegates
      ▼
game.controller.GameStateController           (the domain)
```

The path is symmetric for both transports — TCP and RMI travel through
the same `VirtualServer` interface and end up at the same dispatcher. The
**methods called are identical**; only the wire format differs.

### 4.2 Server → Client (an event)

```text
game.controller.GameStateController            (the domain)
      │   emits events through the EventHandler
      ▼
server.match.GameEventAccumulator              (translates to NetworkResponse)
      │   invokes …
      ▼
server.match.ServerMatchEventBroadcaster             (in-game) — implements
       OR                                        VirtualView
server.lobby.ServerLobbyEventBroadcaster             (lobby) — implements
                                                 LobbyView
      │   calls ClientEventSink.pushEvent(...)
      ▼
server.network.ServerConnectionRegistry        (resolves recipient sinks)
      │
      ▼
─────────────────────────  network  ─────────────────────────
      │
      ▼
client.transport.{tcp,rmi}.{Tcp,Rmi}ClientTransport
      │   pushes the NetworkResponse up to its sink
      ▼
client.transport.ClientEventRouter
      │   classifies by event type
      ▼
client.{lobby,match}.{Client*EventApplier}
      │   updates the local model
      ▼
View re-renders  (CliClientView or GuiClientView via ModelListener / InfoListener)
```

---

## 5. Wire Protocol

### 5.1 `NetworkRequest` (client → server)

```text
{ action, nickname, roomId, payload }
```

- `action` — verb. The legal set is the
  `it.polimi.ingsw.shared.protocol.Action` enum; the dispatcher rejects
  unknown verbs with `Protocol error: unknown action ...`.
- `nickname` — sender identity, bound to the connection on first use.
  Normalised to lower-case by `VirtualServerImpl` at `connect()` time; the server
  treats `Alice`, `ALICE`, and `alice` as the same player.
- `roomId` — target room for room-scoped commands; `null` for the
  lobby. Also case-insensitive (normalised in `RoomId`'s canonical
  constructor).
- `payload` — JSON-compatible map carrying **only action-specific
  fields**. `nickname` and `roomId` are never repeated here.

### 5.2 `NetworkResponse` (server → client)

```text
{ eventType, recipientNickname, roomId, payload }
```

- `eventType` — verb of the notification.
- `recipientNickname` — set for unicast; `null` for broadcasts.
- `roomId` — set for room-scoped events; the client router reads it
  here, never from the payload.
- `payload` — typed DTOs or primitives.

The "no duplicates" rule is enforced **by construction** in
`VirtualServerImpl` (client side) and respected by every
`*Broadcaster` (server side).

### 5.3 The `Action` enum — single source of truth

`shared.protocol.Action` catalogues every legal client → server verb,
each with three pieces of metadata:

| Property                | Purpose                                              |
| ----------------------- | ---------------------------------------------------- |
| `scope` (`LOBBY`/`MATCH`) | Which service handles it on the server             |
| `requiresRoomId`        | Whether the envelope must carry `roomId`             |
| `requiredPayloadKeys`   | Names of the payload fields the verb cannot do without |

The dispatcher's `Action.fromWire(String)` and `action.validate(request)`
are the gatekeepers: nothing reaches `LobbyController` or
`ServerControllerApi` unless the verb exists and the request is
well-formed.

The current verbs are `CREATE_ROOM`, `JOIN_ROOM`, `LEAVE_ROOM`,
`MARK_READY`, `START_ROOM`, `LIST_OPEN_ROOMS` (lobby);
`COLOR_CHOICE`, `PLACE_TOTEM`, `PICK_CARD`, `EXTRA_CARD_PICK`,
`END_TURN`, `SKIP_EXTRA_TURN`, `NEXT_ROUND_ACK`, `RECONNECT` (match).

Notable payload shapes:

- `PICK_CARD` — `fromUpperRow` (boolean) + `position` (int index in the row).
- `EXTRA_CARD_PICK` — `position` (int index in the offer track).
- `NEXT_ROUND_ACK` — no payload; client confirms it has seen the
  round-end overlay. The server advances only after every connected
  player acks.
- `RECONNECT` — no payload; re-attaches a returning connection to an
  ongoing match identified by `roomId`.

> Adding a new verb means editing one file. Both sides stay in sync
> because the client uses `Action.PICK_CARD.wire()` to build envelopes
> and the server uses `Action.fromWire(action.wire())` to parse them.

---

## 6. Identity Rules

Both nicknames and room ids in MESOS are **case-insensitive** and
**whitespace-trimmed**. The single source of truth for the rules is
`shared.protocol.IdentityNormalizer`.

### 6.1 Where the rule is enforced

- **`RoomId(String)`** — the record's canonical constructor passes the
  value through `IdentityNormalizer.normalizeRoomId(...)`. As a
  consequence the auto-generated `equals`/`hashCode` (built from the
  field) become case-insensitive **by construction**:
  `new RoomId("R-1").equals(new RoomId("r-1"))`.
- **`ServerConnectionRegistry`** — every `register` / `bindNickname` /
  `getSink` / lookup runs the input through
  `IdentityNormalizer.normalizeNickname(...)` before touching its
  internal maps.
- **`GameRoomContext`** — `attachPlayer`, `detachPlayer`, and
  `setPlayerReady` normalise their input.
- **`VirtualServerImpl`** — the nickname is normalised at `connect()`
  time, so what travels on the wire is already canonical.
- **Server-side request dispatch** — both transports re-normalise the
  request's nickname before handing it to
  `ServerRequestRouter.submitAsync`, because `dispatchLobby`/`dispatchRoom`
  compare it directly against the canonical (lower-case) form stored in
  `GameRoomContext`/`ServerConnectionRegistry`:
  `TcpServerTransport.resolveNickname` and
  `RmiServerTransport.submitLobbyRequest`/`submitRoomRequest`.
- **`Action.fromWire(String)`** — already case-insensitive (trims and
  upper-cases before lookup).

### 6.2 Uniqueness invariants

There are two uniqueness rules on nicknames:

**Globally unique nicknames.** Enforced by
`ServerConnectionRegistry.bindNickname`: registering a nickname that is
already bound to a different active connection throws
`IllegalArgumentException`. A nickname is freed only when the connection
that holds it is unregistered (disconnects or reconnects), so at any
point in time each canonical nickname maps to at most one connection.

**Unique nicknames inside a room.** Enforced by
`GameRoomContext.attachPlayer`: a room rejects a player whose canonical
nickname is already present among its members.

The registry exposes two scoped lookups:

- `getSink(ConnectionId)` — for unicast lobby responses (e.g.
  `ROOM_LIST`) addressed to the specific connection that asked.
- `getSinkInRoom(nickname, roomId)` — for in-game unicast: the pair
  (nickname, roomId) is unique by the two rules above, and
  `ServerMatchEventBroadcaster.sendTo` uses this to resolve the
  recipient.

`ServerLobbyEventBroadcaster.unicast` iterates over all connections
bound to a nickname (a set that in practice contains exactly one entry)
and pushes the event to each — a lobby-level error like "you cannot
create this room" reliably reaches the player's active connection.

---

## 7. Server-Side Concurrency

### 7.1 Shared executor

`ServerExecutor` exposes a single fixed pool (default 20 daemon
workers). **Both** TCP and RMI transports submit incoming requests to
it via `ServerRequestRouter.submitAsync(...)`. This means:

- The TCP read loop in `TcpClientSession` never blocks on game logic.
- A slow `LobbyControllerImpl.startRoom` (which loads JSON, builds the
  dashboard, creates the controller) does not stall the next read from
  the same client.

### 7.2 Per-room locking

Match actions go through `ServerControllerRouter`, which resolves
the player's `GameStateController` and acquires its monitor before
delegating. With the shared pool, two players from the same room can
land on different worker threads concurrently; the phase controllers
underneath keep mutable per-round state and would race without an
external lock. Synchronising on the controller instance is the
smallest change that makes those mutators safe without touching every
phase class. Different rooms still progress in parallel because each
room owns its own controller monitor.

### 7.3 Atomic lobby transitions

`LobbyControllerImpl.startRoom` and `leaveRoom` wrap their multi-step
state transitions in `synchronized (room)` blocks so a concurrent
request cannot invalidate the precondition between the check and the
action. Per-method synchronisation inside `GameRoomContext` is
preserved for the remaining single-step operations.

### 7.4 Connection registry

`ServerConnectionRegistry` uses coarse `synchronized(this)` for every
mutator and getter. This is appropriate at the project's scale:
contention is dominated by network I/O latency, and the locked region
is extremely short.

---

## 8. Match Lifecycle

1. **Connect.** Client builds a `VirtualServer` for the chosen transport
   and calls `server.connect(host, port, nickname)`.
2. **Lobby.** `server.listOpenRooms()`, then either `createRoom()` or
   `joinRoom()`. Lifecycle events (`ROOM_CREATED`, `ROOM_JOINED`,
   `ROOM_READY_CHANGED`, …) flow back through the dispatcher and update
   the local `ClientLobbyModel`.
3. **Start.** When the host calls `startRoom()`, `LobbyControllerImpl`
   makes the lobby→in-game transition atomic on the room monitor,
   instantiates `PreparationController` and `GameStateController`,
   wires them to a `GameEventAccumulator`, and stores the controller
   in the room directory.
4. **Match.** Each player action goes through `VirtualServerImpl` → dispatcher →
   `ServerControllerRouter` (which acquires the per-room
   controller monitor) → phase controller. Notifications come back
   through `ServerMatchEventBroadcaster` → `ClientEventSink` →
   `ClientEventRouter`.
5. **Round end.** When a round concludes the server waits for every
   connected player to send `NEXT_ROUND_ACK` before advancing to the
   next round; this ensures all clients have seen the round-end overlay.
6. **Teardown.** `EndGameController` emits `GAME_ENDED`; the client
   transitions to its `GAME_ENDED` state and the room is removed by
   `closeRoom`.

### 8.1 Connection loss

Both transports run a single `ConnectionLifecycleHandler` (see
`server.network`) that is invoked by the close-hook BEFORE the dying
connection is removed from the registry. Behaviour:

- **Pre-game** (no controller in the room directory) → delegate to
  `LobbyController.leaveRoom`. The standard path triggers
  `GameRoomContext.detachPlayer`, which:
  - removes the player from the room;
  - if the leaving player was the host AND other players are still
    in the room, promotes the next player in the room as the new
    host (no client request needed);
  - keeps `targetPlayers` unchanged — by design, the room does not
    shrink itself when somebody drops out.
- **In-game** (a controller exists) → forward a synthesised
  `handleTurnEnd(nickname)` to the controller. The match continues;
  the disconnected player simply will not play another turn.

The handler is idempotent and never throws — disconnects happen at
moments where there is nobody on the wire to receive an error
message. TCP wires it via `TcpClientSession`'s close hook; RMI wires
it via `RmiHeartbeatManager` timeout. Both paths converge on
`onConnectionLost(connectionId)`.

### 8.2 Heartbeat

`shared.transport.HeartbeatPolicy` reads `hb.enabled` from
`config.properties` (default `true`). When enabled, both TCP and RMI
transports schedule PING/PONG exchanges; a timeout triggers the same
`onConnectionLost` path as a hard disconnect, so the rest of the
stack is unaware of the difference.

---

## 9. Adding a New Transport

The middleware layer makes this almost mechanical:

1. Implement `server.transport.ServerTransport`. Decode incoming bytes
   into a `NetworkRequest`, then call
   `dispatcher.submitAsync(connectionId, nickname, request, errorSink)`.
   Encode outbound `NetworkResponse`s by registering a `ClientEventSink`
   with the connection registry.
2. Implement a low-level `client.transport.ClientTransport` for the
   client side (read loop + write sink).
3. Add a new `VirtualServer` subclass under
   `client.transport.<your-transport>/` implementing the
   `ClientTransport` interface (`connect`, `disconnect`,
   `sendLobbyRequest`, `sendRoomRequest`, `setEventSink`). The
   bootstrap then builds `new VirtualServerImpl(new YourTransport(...))`.
   `setEventSink` returns events from
   the wire to the `ClientEventRouter`.

No domain code changes. No additional thread pool. No new switch
statement.

---

## 10. Adding a New Action (Verb)

1. Add a new constant to `shared.protocol.Action` declaring its scope,
   `requiresRoomId`, and required payload keys.
2. Add a method to `shared.protocol.VirtualServer` (signature with the
   typed parameters the upper layers will pass).
3. Implement that method in `client.middleware.VirtualServerImpl`
   using `Action.MY_VERB.wire()` and the right `transport.sendXxxRequest`.
4. Add a `case MY_VERB ->` to the right branch
   (`dispatchLobby`/`dispatchRoom`) of `ServerRequestRouter`,
   delegating to `LobbyController` or `ServerControllerApi`.
5. If a new domain method is needed, add it to `ServerControllerApi`
   and implement it in `ServerControllerRouter` +
   `GameStateController`.

The compiler enforces consistency: the dispatcher's switch on the
`Action` enum is exhaustive, so forgetting step 4 fails to compile.
