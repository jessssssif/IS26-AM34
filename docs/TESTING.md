# MESOS Test Suite

This document describes `src/test/java`: how the test suite is organised,
the shared test doubles in `testutil`, and the nine integration/end-to-end
scenarios in `scenario`. It is the testing companion to
[`docs/GAME_ARCHITECTURE.md`](GAME_ARCHITECTURE.md) and
[`docs/NETWORK_ARCHITECTURE.md`](NETWORK_ARCHITECTURE.md), which describe the
production code these tests exercise.

---

## 1. Testing Approach

The suite is built in three layers:

1. **Unit tests** mirror `src/main/java`'s package tree 1:1 — one test class
   per production class (or a small closely-related group), in the same
   package. They isolate one component at a time, mocking collaborators with
   Mockito where needed (e.g. `LobbyView`, `EventHandler`, `ClientTransport`).
2. **Scenario tests** (`scenario` package, §5) cross package boundaries —
   `game` + `server` + `client` + `shared` together — and drive real
   collaborators wired together close to how production wires them. They
   prove that the units actually cooperate: a full game reaches `GAME_ENDED`,
   a disconnect broadcasts the right events to the right sinks, two rooms
   stay isolated, a finished game lands in the database.
3. **Shared test doubles** (`testutil` package, §3) back both layers: small,
   dependency-free recorders that stand in for the production
   `EventHandler` / `ClientEventSink` implementations and a JavaFX
   label-scraping helper.

`scenario` and `testutil` are test-only support code — unlike every package
under `src/main/java`, neither has a `package-info.java`, since they are not
part of the production package taxonomy described in
[`docs/GAME_ARCHITECTURE.md`](GAME_ARCHITECTURE.md) /
[`docs/NETWORK_ARCHITECTURE.md`](NETWORK_ARCHITECTURE.md).

---

## 2. Package Map

```text
src/test/java/it/polimi/ingsw
├── game
│   ├── controller            # GameStateControllerTest
│   │   └── phases             # 12 classes — one per phase controller
│   ├── model                  # Player*Test, dashboard/, cards/, enums/
│   └── utility                 # ConfigLoaderTest, SystemInfoTest, factory/
├── client
│   ├── bootstrap, lobby, match, middleware  # controllers, proxies, models
│   ├── transport/{rmi,tcp}     # transport unit tests
│   └── view, view/gui/controller            # CLI + JavaFX scene controllers
├── server
│   ├── bootstrap, lobby, match, middleware, network
│   ├── db                       # SqlResultRepositoryTest (H2), NoOpResultRepositoryTest
│   └── transport/{rmi,tcp}
├── shared
│   ├── lobby, match, match/view, protocol, transport/{rmi,tcp}
├── scenario                      # 9 integration / end-to-end tests — §5
└── testutil                        # shared test doubles — §3
    ├── RecordingEventHandler
    ├── RecordingClientEventSink
    └── FxText
```

---

## 3. Shared Test Doubles (`testutil`)

### 3.1 `RecordingEventHandler`

A test double for `game.controller.listener.EventHandler` (the
domain-to-transport accumulator described in
[`docs/GAME_ARCHITECTURE.md` §5.2](GAME_ARCHITECTURE.md#52-eventhandler--accumulator-pattern)).
Each `addEvent(key, value)` call accumulates into an in-progress map;
`sendAllEvents()` snapshots and flushes it. Two independent views of the
recorded events are kept:

- **`events()`** — the full, append-only history. Nothing is ever removed,
  so `has(eventName)`, `count(eventName)` and `allOf(eventName)` always see
  everything ever sent.
- **`consume(eventName)`** — a separate FIFO queue, seeded with the same
  events as they are flushed but drained as they are consumed. This supports
  "pop the next X, inspect its payload, then assert no further X was sent"
  without losing the full history other assertions in the same test may still
  need.

`reset()` clears both queues plus any in-progress (unflushed) event. This is
the workhorse double for `game.controller.phases` unit tests and for every
"direct controller drive" scenario in §5 (5.1–5.6).

### 3.2 `RecordingClientEventSink`

A test double for `shared.protocol.ClientEventSink`, used by scenario tests
that register real `server.network.ServerConnectionRegistry` connections and
need to inspect what `server.match.ServerMatchEventBroadcaster` actually
pushes to each player — e.g. `PLAYER_DISCONNECTED`, `MATCH_SUSPENDED`,
`GAME_STATE_SNAPSHOT`. It mirrors `RecordingEventHandler`'s dual-queue design
(`events()`/`has`/`count`/`allOf` vs. `consume`/`reset`), but at the
`NetworkResponse` level instead of the raw `Map<String, Object>` level.

All methods are `synchronized`: `pushEvent` can be called from a background
thread (e.g. the suspend-timeout scheduler in
`server.network.ConnectionLifecycleHandler`), so the recorder must be safe to
read from the test thread concurrently with pushes from a timer thread.

### 3.3 `FxText`

A tiny JavaFX helper: `collectText(Node root)` walks a scene graph and
concatenates the text of every `Labeled`/`Text` node it finds. Shared by
`client.view.gui.GuiSceneControllerTest` (single-scene tests) and
`scenario.FullGameGuiScenarioTest` (§5.5), so both can assert on the text
actually shown to the user without depending on each other.

---

## 4. Unit Tests

### 4.1 `game` — domain model & phase controllers

Mirrors the `game` package described in
[`docs/GAME_ARCHITECTURE.md`](GAME_ARCHITECTURE.md). Highlights:

- `game.controller.phases` has one test class per phase controller
  (`PreparationControllerTest`, `GameStartControllerTest`,
  `RoundControllerTest` + `RoundControllerResolutionTest` +
  `RoundControllerErrorEventsTest` + `RoundControllerDisconnectTest`,
  `EventStartControllerTest`, `ChangeDashboardControllerTest`,
  `EndGameControllerTest`, plus `PickableRefreshTest`,
  `PlayerControllerPickCardTest` and `ExtraTurnBuildingTimingTest` for
  cross-cutting pick/turn behaviour). All drive a hand-built
  `GameStateController` over a `Dashboard` produced by
  `DashboardFactory`/`PreparationController` and assert on a
  `RecordingEventHandler`.
- `game.model.cards` covers the polymorphic card hierarchy: one test class
  per concrete `CharacterCard` (`ArtistCardTest`, `InventorCardTest`,
  `PickerCardTest`, `ShamanCardTest`, `Constructor*`), per event card
  (`HuntEventTest`, `RitualEventTest`, `PaintingsEventTest`,
  `SustentanceEventTest`, `EventCardPriorityTest`), and building-card
  behaviour/end-game scoring (`BuildingEffectsTest`,
  `BuildingEndGameScoringTest`, `BuildingDataAndViewTest`).
- `game.model.dashboard` covers the board itself: placement, totem return,
  era transitions, deck composition (`DashboardPlacementTest`,
  `DashboardReturnTotemTest`, `EraTransitionTest`, `DashboardDeckTest`,
  `DashboardAdvancedTest`, `DashboardEventResolutionTest`).
- `game.model.enums.EnumIntegrityTest` checks every game enum against its
  expected member set — catches typos/renames in `Color`, `CharacterType`,
  `BuildingName`, `EventCardType`, etc. at compile-independent test time.
- `game.utility.factory` covers JSON-driven card/dashboard construction
  (`CardFactoryTest`, `DashboardFactoryTest`,
  `BuildingFactoryBasePrestigeTest`, `FactoryDispatchAndErrorPathTest`).

### 4.2 `client` — controllers, models, transports, views

Mirrors the `client` package described in
[`docs/NETWORK_ARCHITECTURE.md`](NETWORK_ARCHITECTURE.md). Highlights:

- `client.lobby`/`client.match` test the `DefaultClient*Controller`s and the
  `*Model`/`*EventApplier` pairs that turn incoming `NetworkResponse`s into
  observable state (`DefaultClientLobbyControllerTest`,
  `ClientLobbyModelErrorTrackingTest`, `DefaultClientMatchControllerTest`).
- `client.middleware.ServerProxyImplTest` and
  `client.transport.ClientEventRouterTest` cover envelope construction and
  event dispatch independent of any concrete transport.
- `client.transport.{rmi,tcp}` test `RmiClientTransport`/`TcpClientTransport`
  against fakes of the server-side counterparts (handshake, heartbeat,
  disconnect handling).
- `client.view` covers the CLI: `CliClientViewTest` (unit) and
  `CliEndToEndScreenTest` (per-phase screen rendering from hand-built
  models — the single-phase counterpart to `scenario.FullGameCliScenarioTest`,
  §5.4).
- `client.view.gui.controller` covers individual JavaFX scene controllers
  (`CardRowRendererTest`, `OfferTrackRendererTest`, `GameImageLoaderTest`,
  `GameNotificationServiceTest`) and `GuiSceneControllerTest` for full-scene
  assertions via `FxText` (§3.3) — the single-scene counterpart to
  `scenario.FullGameGuiScenarioTest` (§5.5).

### 4.3 `server` — lobby, network, middleware, persistence

Mirrors the `server` package described in
[`docs/NETWORK_ARCHITECTURE.md`](NETWORK_ARCHITECTURE.md). Highlights:

- `server.lobby` covers room lifecycle in isolation
  (`LobbyServiceImplTest`, `LobbyServiceUniquenessTest`,
  `LobbyBroadcasterTest`).
- `server.network` covers connection bookkeeping and the FA4
  disconnect/reconnect/suspend hooks at unit scope
  (`ServerConnectionRegistryTest`, `ConnectionLifecycleHandlerTest`,
  `HeartbeatAndReconnectionTest`) — the network-edge counterpart to the
  full-stack scenarios in §5.7/§5.8.
- `server.middleware` covers request dispatch and concurrency
  (`ServerRequestRouterTest`, `ServerExecutorTest`,
  `MiddlewareConcurrencyTest`).
- `server.db` covers result persistence: `NoOpResultRepositoryTest` for the
  no-op default, and `SqlResultRepositoryTest` for the real
  `SqlResultRepository` against an embedded **H2** database running in MySQL
  compatibility mode. Production calls MySQL stored procedures
  (`sp_save_result`, `sp_get_ranking`); since H2's procedural SQL is
  incompatible, the test creates H2 `ALIAS`es with the same names pointing at
  `TestProcedures` (plain Java methods), so the same
  `CallableStatement`-based repository code path is exercised. Each test gets
  its own H2 database via a UUID-suffixed JDBC URL, so tests never see each
  other's rows. `scenario.GameResultPersistenceScenarioTest` (§5.6) reuses
  this exact setup.

### 4.4 `shared` — wire protocol & view DTOs

Mirrors the `shared` package described in
[`docs/NETWORK_ARCHITECTURE.md`](NETWORK_ARCHITECTURE.md). These are mostly
record/serialisation tests with no behaviour to mock:
`shared.protocol` (`NetworkResponseTest`, `NetworkRequestTest`, `RoomIdTest`,
`ConnectionIdTest`, `IdentityNormalizerTest`, `TransportTypeTest`,
`ClientEventSinkTest`), `shared.lobby` (room/request DTOs), and
`shared.match.view` (one test per `*View` record used in
`CardViewBuilder`/`GAME_STATE_SNAPSHOT` payloads).

---

## 5. Scenario Tests (`scenario`)

All nine classes drive a real game to completion or to a specific decision
point; none of them mock the `game` domain model. They fall into two wiring
styles:

- **Direct controller drive** (§5.1–§5.6): `PreparationController.prepare()`
  builds `Player`s + `Dashboard`, a `GameStateController` is constructed
  directly over them, and events are observed through a
  `RecordingEventHandler` (or, for §5.6, a real broadcaster — see below). No
  `LobbyServiceImpl`, no network registry.
- **Real network/lobby wiring** (§5.7–§5.9): a real
  `ServerRoomDirectory` + `ServerConnectionRegistry` + `LobbyServiceImpl` +
  `ConnectionLifecycleHandler` are constructed, rooms are created/joined/
  started exactly as a real client would, and one `RecordingClientEventSink`
  per player stands in for each player's connection. The only mock in any of
  these three classes is `LobbyView`, a thin notification interface.

### 5.1 `GameSimulationScenarioTest`

End-to-end simulations driven entirely through `GameStateController`'s
public API — the same surface a real network client would use. Each test
starts from `PreparationController.prepare()`, assigns colours, then drives
every round (totem placement → card picks → turn end → extra turns) until
`GAME_ENDED`, asserting on the event stream and player state rather than
internal model fields. It is the broadest smoke test of the controller event
vocabulary:

- `GAME_ENDED` fires exactly once for every supported player count (2–5),
  with a `winners` list and one scores entry per player (each carrying
  nickname/prestige/food).
- `GAME_STARTED`, `DASHBOARD_REFRESH`, `ALL_TOTEMS_PLACED`,
  `RESOLVING_ROUND_EVENTS`, `NEW_ERA`, `SUSTENTANCE_RESOLVED` each fire at
  least once; `TOTEM_PLACED`/`TOTEM_RETURNED`/`TURN_ENDED` fire the expected
  number of times per round/player.
- The winner's prestige is `>=` every other player's (2- and 3-player games).
- Error paths: a duplicate colour choice, a wrong-player totem placement, and
  a card pick attempted before the totem is placed are each rejected with
  `ERROR` and do not advance the phase.
- 2-player starting food is 2/3; 5-player starting food follows the 2/3/3/4/4
  distribution.
- `@RepeatedTest(3)` games for 2/3/4 players always complete despite
  randomised turn order; two sequential 2-player games complete
  independently.
- No player ends with prestige saturated at `Integer.MIN_VALUE` (overflow
  guard) or with negative food.

### 5.2 `GameRulesScenarioTest`

Despite the package name, this is the **rules-correctness** suite rather
than a cross-layer integration test: each test hand-configures a `Dashboard`
(specific cards/buildings in specific tribes) and asserts the exact
prestige/food delta the rulebook requires, via the shared
`runFullGame(playerCount)` helper and a `RecordingEventHandler`. Covers:

- **Sustentance** — PP loss for unfed characters, partial-pay-before-PP-loss,
  the Picker's 3-food discount, and that characters are kept even if unfed.
- **Hunt** — hunters grant food and PP; the `HuntBoost` building adds extra
  food/PP per hunter; no hunters means no gain.
- **Ritual** — highest-star player gains PP, lowest-star loses PP;
  `RitualShield` protects the loser; an all-tied tribe nets to zero; a middle
  player is unaffected.
- **Paintings** — at/below the artist threshold loses PP, above it gains PP
  per artist, and zero artists loses PP.
- **Last-position penalty** — a player with food loses 1 food
  (`TOTEM_RETURNED` fires); a player with no food loses 2 PP instead.
- **Mandatory pick enforcement** — a turn cannot end while character cards
  are still pickable and picks remain.
- **Constructor discount** — reduces building food cost, floored at 0.
- **End-game tiebreak** — more food wins when PP is tied.
- **Multi-event ordering** — Hunt resolves before Sustentance in the same
  round; Sustentance always resolves last (highest priority) among all
  events.
- **End-game scoring** — Artists score 10 PP per pair (2 artists → 10, 4 → 20
  PP), Constructors contribute their end-game PP.
- Full 2-/3-player games: `GAME_ENDED` carries a valid winner, round events
  fire in the expected sequence, `TURN_ENDED` fires per player per round, and
  **no `ERROR` events** occur during normal play.

### 5.3 `GamePropertyScenarioTest`

Property-style end-to-end simulations: full games are driven under both
deterministic and randomised play strategies — a `TotemStrategy`
(`LEFTMOST`/`MOST_UPPER`/`MOST_LOWER`/`RANDOM`) and a `CardStrategy`
(`FIRST`/`LAST`/`RANDOM`), combined into `SimulationProfile(players, seed,
totemStrategy, cardStrategy)`. Two `@ParameterizedTest` groups:

- **"Deterministic full-game simulations end with coherent scoring"** — a
  fixed set of profiles, asserting the final winner is consistent with the
  prestige-first / food-tiebreak rule regardless of which strategy was used
  to reach `GAME_ENDED`.
- **"Randomized full-game simulations remain stable"** — a wider/seeded set
  of profiles, asserting the game always reaches a coherent end state without
  errors.

### 5.4 `FullGameCliScenarioTest`

Drives a complete 2-player, 10-round game through `GameStateController` and,
after each round, mirrors the local player's state onto a
`ClientMatchModel` via `ClientMatchEventApplier` (the same applier production
uses), then renders it with `CliClientView`. Assertions per round are
deliberately loose — the CLI must not crash, must not print an empty screen,
and must reflect that round's resources/turn order. Phase-specific format
checks already live in `client.view.CliEndToEndScreenTest` (§4.2); this test
proves the **end-to-end contract** — server advances → screen shows the right
info — across the `game`, `client`, and `shared` package boundaries.

### 5.5 `FullGameGuiScenarioTest`

The JavaFX analogue of §5.4: drives the same 2-player, 10-round game and,
after each round, checks that `GameSceneController`'s labels (read via
`FxText`, §3.3) follow the `ClientMatchModel`. It complements
`GuiSceneControllerTest` (§4.2), which tests each scene in isolation — this
one proves the scene's Observer wiring survives a full game and reflects the
final state. The JavaFX toolkit is started once via `Platform.startup` in a
`@BeforeAll`, gated by a `CountDownLatch`. **Disabled when
`-Dskip.gui.tests=true`** (see §6), for CI environments without a display.

### 5.6 `GameResultPersistenceScenarioTest`

The persistence counterpart to `GameRulesScenarioTest.runFullGame` (§5.2):
proves that a full game driven to `GAME_ENDED` actually persists every
player's result through a **real** `SqlResultRepository` (not
`NoOpResultRepository`), and that `SqlResultRepository.getRanking(int)`
afterwards matches exactly the scores carried by `GAME_ENDED`. The H2-against-
MySQL-aliases setup is copied verbatim from `SqlResultRepositoryTest` (§4.3),
including the per-test UUID database for isolation.

Unlike §5.1–§5.5, the game here is wired to a **real**
`ServerMatchEventBroadcaster` via `GameEventAccumulator` and a real
`ServerConnectionRegistry` (the controller is built manually, not through
`LobbyServiceImpl`, because the latter doesn't expose the
`players`/`dashboard`/`controller` references this test needs). Consequently
prompts (`PLACE_YOUR_TOTEM`, `YOUR_TURN`, `EXTRA_TURN_ACTION`) are read from a
`RecordingClientEventSink` per player rather than from a single
`RecordingEventHandler`'s `"recipient"`-tagged maps. Two tests:

- A fresh H2 database starts with an empty ranking before any game completes.
- A full 2-player game persists the `GAME_ENDED` scores, and `getRanking`
  matches them afterwards.

### 5.7 `DisconnectReconnectScenarioTest`

End-to-end test of the disconnect/reconnect side of the FA4 resilience flow,
through the **real** production wiring (`ServerConnectionRegistry`,
`ServerRoomDirectory`, `LobbyServiceImpl`, `ConnectionLifecycleHandler`) —
only `LobbyView` is mocked. It deliberately sits a layer above
`game.controller.phases.RoundControllerDisconnectTest`, which calls
`GameStateController.markDisconnected`/`markReconnected` directly on a
hand-built `RoundController` with no network registry or lobby service
involved; here the disconnect/reconnect is driven from the **network edge**
(`ConnectionLifecycleHandler.onConnectionLost` /
`LobbyService.reconnect`).

Setup: a 2-player room ("alice", "bob") is created, joined, marked ready and
started via `LobbyServiceImpl`, with one `RecordingClientEventSink` per
player. Both players then choose a colour — for a 2-player game this
immediately advances the match past colour-choice into the placement round,
so the reconnect snapshot's `interactionState` reflects a round-phase state
(`PLACE_TOTEM`/`WAITING`), not the initial colour prompt. Three tests:

- Disconnecting the waiting player during the placement round broadcasts
  `PLAYER_DISCONNECTED` and `MATCH_SUSPENDED` to the whole room.
- Reconnecting resumes the match, broadcasts `PLAYER_RECONNECTED` and
  `MATCH_RESUMED` to the room, and sends a `GAME_STATE_SNAPSHOT` only to the
  rejoining player.
- After a disconnect/reconnect cycle, the round controller keeps processing
  the placement round without errors.

### 5.8 `MatchSuspensionTimeoutScenarioTest`

End-to-end test of the suspend-timeout side of FA4, using the same real
wiring as §5.7. It deliberately avoids the `ConfigLoader`
reflection-override-at-class-load pattern used elsewhere (e.g.
`HeartbeatAndReconnectionTest`): `ConnectionLifecycleHandler`'s suspend
timeout is a `private static final long` initialised once per JVM from
`match.suspend.timeout.seconds` (default 60s), and Surefire runs the whole
module in one shared JVM — by the time this class could override it, another
test class may already have fixed the constant at 60. Instead:

- **Timer cancellation** is verified the same way as §5.7: a real disconnect
  arms the suspend timer, and a real reconnect must cancel it — observable
  via the `MATCH_RESUMED` broadcast, which `onPlayerReconnected` only sends
  when the cancel actually happened. No waiting for the real 60s timeout.
- **Timer expiry** is verified by invoking the private
  `declareTimeoutWinner(RoomId)` method directly via reflection, after a real
  disconnect has put the room into a suspended state with a sole survivor —
  exercising the exact logic the scheduled task would run on expiry,
  deterministically and without waiting.

Three tests:

- A disconnect arms the suspend timer; reconnecting before it fires cancels
  it and broadcasts `MATCH_RESUMED`.
- When the suspend timeout fires, the sole survivor is declared the winner
  via `MATCH_TERMINATED` and the room is closed.
- In a 3-player room, `MATCH_SUSPENDED` only fires after the **second**
  disconnect drops the active-player count to 1.

### 5.9 `MultiRoomConcurrencyScenarioTest`

The multi-room counterpart to §5.7: identical wiring (a real
`LobbyServiceImpl` driving real `GameStateController`s, one
`RecordingClientEventSink` per player), but **two** rooms are created side by
side — "alice"/"bob" in room 1, "carol"/"dave" in room 2 — to prove room
isolation. Setup mirrors §5.7's per-room setup for both rooms; for 2-player
games, both pairs choosing colours immediately advances both rooms into the
placement round, so by the end of setup every sink already holds the full
setup chain (`PREPARATION_COMPLETE`, `COLOR_ASSIGNED`, `GAME_STARTED`,
`PLACE_YOUR_TOTEM`, ...). Three tests:

- Events broadcast in room 1 never reach room 2's sinks, and vice versa
  (`NetworkResponse.roomId()` never leaks across rooms).
- `ServerRoomDirectory.getControllerForPlayer` resolves each player to their
  own room's controller, never the other room's.
- Driving a totem placement in room 1 produces no events at all in room 2's
  sinks.

---

## 6. Running the Tests

- **`mvn test`** — runs the entire suite (unit + scenario).
- **`mvn test -Dskip.gui.tests=true`** — skips
  `FullGameGuiScenarioTest` (§5.5), for CI environments without a display.
- **`mvn jacoco:report`** (or just `mvn test`, which also runs the `report`
  goal) — generates a coverage report at `target/site/jacoco/index.html`.
- The SQL-persistence tests (§4.3, §5.6) use an embedded **H2** database in
  MySQL compatibility mode and need no external services — each test class
  creates and tears down its own schema.
