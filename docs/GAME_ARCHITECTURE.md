# MESOS Game Domain Architecture

This document describes the `game` package: the board-game domain model,
the card hierarchy, and the phase state machine that drives one match from
setup to the final leaderboard. It is the domain-side companion to
[`docs/NETWORK_ARCHITECTURE.md`](NETWORK_ARCHITECTURE.md), which describes
how this layer is wired to clients.

---

## 1. Architectural Pillars

1. **Observer-based MVC.** `Player` and `Dashboard` are the only mutable
   model classes. Every state change (food, prestige, card acquired, totem
   moved, row refilled, era changed, game ended, …) fires a callback on
   `PlayerListener` / `DashBoardListener`. The model never imports a
   controller or network class.
2. **One coordinator, many phase controllers.** `GameStateController` is
   the single class that implements `ServerControllerApi` (incoming
   player commands) **and** both listener interfaces (outgoing model
   events). It owns the round loop and delegates each phase's logic to a
   small, focused phase controller under `game.controller.phases`.
3. **Polymorphic card effects — no central switch.** `Card` is the
   abstract root for `CharacterCard`, `BuildingCard` and `EventCard`.
   Every rule from the rulebook (discounts, event bonuses, end-game
   multipliers, extra turns, …) is implemented as a method override on the
   relevant concrete subclass. Phase controllers and `Dashboard` call the
   abstract methods polymorphically; they never `instanceof`-switch on
   `BuildingName`/`CharacterType`/`EventCardType`.
4. **`EventHandler` accumulator — domain/transport decoupling.** The
   domain never serialises JSON or knows about sockets. It calls
   `addEvent(key, value)` repeatedly to build one outgoing message, then
   `sendAllEvents()` to flush it. In production the handler is
   `server.match.GameEventAccumulator`; in tests it is
   `testutil.RecordingEventHandler`; the standalone default is
   `EventHandlerImpl` (prints JSON to stdout). See
   [`docs/NETWORK_ARCHITECTURE.md` &sect;4.2](NETWORK_ARCHITECTURE.md#42-server--client-an-event).
5. **Client-identifier resolution.** Clients send only a tile index, a
   1-based row position, or a card's enum name — never an object
   reference. `GameStateController` resolves these to the real `OfferCard`
   / `Card` instances living inside the `Dashboard` before delegating to a
   phase controller, because the model mutates that exact instance (e.g.
   `Dashboard#placeTotem`).

---

## 2. Package Map

```text
it.polimi.ingsw.game
├── model
│   ├── Player                  # food, prestige, character/building tribe, color, online flag
│   ├── dashboard
│   │   ├── Dashboard           # rows, offer track, leaderboard, decks — the board
│   │   ├── OfferCard           # one offer-track tile (food / pick allowances)
│   │   ├── OfferTrace          # ordered list of OfferCards (the offer track)
│   │   └── PositionCard        # one turn-order-tile slot (food bonus / malus)
│   ├── cards
│   │   ├── Card                 # abstract root: Era, CardType, isPickable, on-pick effect
│   │   ├── CharacterCard         # abstract: always pickable, no food cost
│   │   ├── BuildingCard           # concrete base: cost + basePrestige, effect hooks
│   │   ├── EventCard             # abstract: never pickable, resolved end-of-round
│   │   ├── ExtraPickCallback     # functional hook: building → "grant extra pick"
│   │   ├── character             # Hunter, Shaman, Artist, Constructor, Inventor, Picker
│   │   ├── buildings              # 14 BuildingCard subclasses (one per effect)
│   │   └── events                 # Hunt, Ritual, Paintings, Sustentance
│   ├── enums                    # CardType, Era, CharacterType, EventCardType,
│   │                             # BuildingName, Color, InventorIcon, CardChoice
│   └── listener
│       ├── PlayerListener       # card/food/prestige change callbacks
│       └── DashBoardListener    # totem/row/event/era/game-end callbacks
├── controller
│   ├── GameStateController      # central coordinator (round loop owner)
│   ├── listener
│   │   ├── EventHandler         # addEvent/sendAllEvents accumulator contract
│   │   └── EventHandlerImpl     # default impl: JSON line to stdout
│   └── phases
│       ├── PreparationController     # build dashboard, tribal deck, players
│       ├── GameStartController       # color choice → random totem placement
│       ├── RoundController           # placement (Phase 1) + action (Phase 2)
│       ├── PlayerController           # one player's place/pick/return
│       ├── EventStartController      # resolve lower-row events, in priority order
│       ├── ChangeDashboardController # discard/refill rows, era transition
│       ├── EndGameController         # final scoring, winner(s), persistence
│       └── PhaseCallback             # @FunctionalInterface: phase-done hand-back
└── utility
    ├── ConfigLoader / SystemInfo     # config.properties accessors, JVM diagnostics
    ├── factory
    │   ├── CharacterFactory / BuildingFactory / EventFactory  # JSON → Card subclass
    │   ├── CardFactory                # assembles the tribal + building decks, players
    │   └── DashboardFactory           # builds Dashboard + offer track + leaderboard
    ├── json
    │   └── JsonLoader                 # reads /cards/{characters,buildings,events}.json
    └── exceptions
        └── CardPickException          # INSUFFICIENT_FOOD / UNSUPPORTED_CARD_TYPE / NULL_ARGUMENT
```

---

## 3. Domain Model

### 3.1 `Player`

Holds `nickname`, `food`, `prestige`, `color`, the `online` flag, and two
ordered tribes: `characterDeque` (`List<CharacterCard>`) and
`buildingDeque` (`List<BuildingCard>`). Every mutator
(`addFood`/`removeFood`, `addPrestige`/`removePrestige`,
`addCharacterCard`, `addBuildingCard`) notifies registered
`PlayerListener`s — `GameStateController` is the only listener in
production, translating each callback into a `NetworkResponse` (e.g.
`FOOD_CHANGED`, `CHARACTER_ADDED`, `BUILDING_ADDED`).

Building-cost queries live here because they depend on the whole tribe:
`getTotalConstructorDiscount()` sums every Constructor's discount;
`getEffectiveCost(card)` subtracts that from the printed cost (floor 0);
`canAfford(card)` compares against current food. `equals`/`hashCode` are
defined on `nickname` alone, so `Map<Player, …>` keys stay valid even if a
player object is rebuilt across a reconnection.

`calculateEndGamePrestige()` (called once by `EndGameController`) computes
the full end-of-game score contribution — see [§7.2](#72-end-of-game-scoring).

### 3.2 `Dashboard`

The board: `upperRow`/`lowerRow` (event + character cards),
`upperBuildingCard`/`lowerBuildingCard` (buildings, tracked separately so
era transitions can move them independently of the character/event slice),
the central tribal `deque`, the `buildingDeque` (undealt Era II/III
buildings), the `offerTrace`, and the `leaderboard` (turn-order tile,
`List<PositionCard>`). `getUpperRowTotal()`/`getLowerRowTotal()` merge the
card slice with the building slice for client snapshots.

Key operations, all of which notify `DashBoardListener`:

- **Totem placement/return** — `placeTotem`, `returnTotem(player[,
  lastSlot])` (§3.4).
- **Picking** — `removeCard(card, player, fromUpper)`: removes the card,
  and if removing it changes pickability for the rest of the row (a
  building bought, or a discount-granting Constructor picked), calls
  `refreshPickableCards` for the acting player.
- **Round-end refresh** — `discardLowerRow()`, `moveUpperToLower()`,
  `refillUpperRow(numPlayers)`, `refillLowerRow(numPlayers)`,
  `checkAndHandleNewEra()`. Driven by `ChangeDashboardController` (§6.5).
- **Event resolution** — `resolveEvents(players)` (mid-game, lower row
  only) and `resolveFinalRoundEvents(players)` (last round, both rows,
  only when `deque.isEmpty()`). Both extract `EventCard`s via
  `extractEvents`, sort by `EventCard.getPriority()`, and call
  `activateEffect(players, listeners)` on each (§4.4, §6.4).
- **Pickability** — `refreshPickableCards(player, remainingUpper,
  remainingLower)` builds the upper/lower pickable lists by calling
  `card.isPickable(player)` on every card in the merged rows, then fires
  `onRefreshPickableCard`. This is the **only** source of truth for
  whether a pick is legal; `BOARD_ROWS_UPDATED` shows the whole physical
  board (including unaffordable buildings and events) for rendering.

### 3.3 Offer Track — `OfferCard` / `OfferTrace`

`OfferTrace` is an ordered, immutable-from-outside list of `OfferCard`s —
the offer track tiles A–G, left to right. Each `OfferCard` carries:
`letterOrder` (its position, also the wire tile index), `color` (which
player's totem currently sits here, or `null` if free), `food` (food
granted on placement), and `picksFromUpper`/`picksFromLower` (how many
cards the occupant may pick from each row during Phase 2).

Tile availability depends on player count (`DashboardFactory`):

| Tile | Min players | Picks upper | Picks lower | Food on placement |
| ---- | ----------- | ----------- | ----------- | ------------------ |
| A    | 5           | 0           | 0           | 3                   |
| B    | 2           | 0           | 1           | 0                   |
| C    | 2           | 1           | 0           | 0                   |
| D    | 3           | 0           | 2           | 0                   |
| E    | 2           | 1           | 1           | 0                   |
| F    | 2           | 2           | 0           | 0                   |
| G    | 4           | 2           | 1           | 0                   |

Tile A (5-player games only) is a pure food tile — no card picks.

### 3.4 Turn-Order Tile — `PositionCard`

`leaderboard` is an ordered `List<PositionCard>`, one slot per player,
each holding a `color` (which player currently occupies the slot), a
`foodBonus` and a `malus`. `getPlayersInTurnOrder` reads slot 0 → last as
the **Phase 1 placement order** for the round.

When a totem **returns** (`Dashboard#returnTotem`), it goes to the first
free slot (or the *last* free slot if `lastSlot=true`, used for
disconnected players — see [§8](#8-resilience-disconnect-reconnect-suspension)).
Landing on a slot applies its bonus/malus immediately:

| Slot (1-based) | 2 players | 3 players | 4 players | 5 players |
| -------------- | --------- | --------- | --------- | --------- |
| 1st            | +1 food   | +2 food   | +2 food   | +3 food   |
| 2nd            | malus     | 0         | +1 food   | +1 food   |
| 3rd            | —         | malus     | 0         | 0         |
| 4th            | —         | —         | malus     | 0         |
| 5th            | —         | —         | —         | malus     |

- **`+N food`** — the player gains `N` food, plus any extra food from
  `TotemBonus` buildings (`Player#getTotemExtraFoodFromBuildings`); fires
  `onTotemReturned`.
- **`malus`** — if the player has ≥1 food, they lose 1 food
  (`onTotemReturned` with `foodBonus = -1`); otherwise they lose 2
  prestige (`onLastPositionPenalty`). The malus slot is always the last
  slot for the given player count, so it doubles as "last place".

---

## 4. Card Hierarchy

### 4.1 `Card` (abstract root)

Every card has an `Era` (`I`/`II`/`III`/`X`) and a `CardType`
(`CHARACTER`/`BUILDING`/`EVENT`). `isPickable(player)` **must never
throw** — it is called for every card on every `refreshPickableCards`
pass. `activateOnPickEffect(player)` is the immediate on-pick hook
(default no-op); `getNormalName()` returns the stable wire identifier
(the relevant enum's `.name()`), used both as `toString()` and as the
`"card"` field in `CARD_PICKED`/`CHARACTER_ADDED`/`BUILDING_ADDED` events.
`getViewExtras()` returns a `Map<String,String>` of subclass-specific
fields consumed by `shared.match.view.CardViewBuilder` to build the
client-facing `CardView` — each subclass contributes its own keys (cost,
era values, character extras, …) with no central switch.

### 4.2 Character Cards (`game.model.cards.character`)

`CharacterCard` is always `isPickable` (no food cost at pick time); its
food upkeep is deferred to the Sustentance event (§4.4). One subclass per
`CharacterType`:

| Type          | Effect |
| ------------- | ------ |
| **Hunter**     | On pick (if `meal` is set): 1 food per Hunter already in the tribe, via `Player.triggerHunterMealBonus()`. Contributes to the Hunt event. |
| **Shaman**     | Carries 1–3 star icons (`getStars()`), summed via `Player.countShamanStars()` to resolve the Ritual event. |
| **Artist**     | Counted during the Paintings event; contributes end-game prestige per **pair** of Artists. |
| **Constructor**| Reduces every building's food cost by a fixed `discountFood` for as long as it is in the tribe (stacks across multiple Constructors); contributes a fixed end-game prestige value. |
| **Inventor**   | Carries one of ten `InventorIcon` values; end-game prestige is proportional to the number of **distinct** icons collected. |
| **Picker**     | Grants a flat food discount during the Sustentance event; never grants food directly. |

### 4.3 Building Cards (`game.model.cards.buildings`)

`BuildingCard` is the concrete base: a food `cost`, a printed
`basePrestige` (laurel wreath, possibly 0), and a set of effect hooks with
default no-op/zero implementations (`getHuntFoodBonus`,
`getShamanStarBonus`, `isRitualShield`, `applyRitualBoost`,
`getPaintingFoodPerArtist`, `getSustentanceDiscount`,
`getTotemBonusExtraFood`, `extraPickCard`, `onCharacterAdded`,
`onBuildingAdded`, `calculateEndGamePrestige`). `isPickable(player)` is
`true` iff `player.getFood() >= player.getEffectiveCost(this)`. The 14
subclasses, grouped by role:

**End-game scoring:**

- `Ending6Character` — prestige per complete set of all six character
  types acquired **after** this building.
- `EndingBoost` — extra prestige equal to the sum of the player's
  Constructors' end-game values.
- `EndingCharacters` — fixed prestige per tribe character matching a
  configured `CharacterType`.
- `SetEndingPoints` — unconditional flat prestige bonus.

**Event modifiers:**

- `HuntBoost` — extra food **and** prestige per Hunter during Hunt.
- `PaintingBoost` — extra food per Artist during Paintings.
- `RitualBoost` — doubles prestige gained during Ritual for a sole
  winner.
- `RitualShield` — prevents prestige loss during Ritual.
- `DiscountSustentance` — reduces the Sustentance food cost for tribe
  characters of a configured type.

**Acquisition-time / turn-flow:**

- `InventorPair` — grants food whenever a new matching pair of Inventor
  icons is completed **after** acquisition (via `onCharacterAdded`).
- `Set6Characters` — grants food whenever a new complete set of six
  character types is formed after acquisition (via `onCharacterAdded`).
- `ShamanDominance` — adds virtual Shaman star icons during Ritual
  (`getShamanStarBonus`).
- `TotemBonus` — extra food when the totem returns to a food-bonus slot
  (`getTotemBonusExtraFood`, applied in `Dashboard#returnTotem`).
- `ExtraTurn` — grants the owner one additional upper-row pick after all
  totems have returned, via `extraPickCard(player, ExtraPickCallback)` →
  `RoundController.startExtraTurnAction` (§6.3).

Building effects pull tunable numbers (discount amounts, bonus food /
prestige, thresholds) from `config.properties` via `ConfigLoader` rather
than hardcoding them.

### 4.4 Event Cards (`game.model.cards.events`)

`EventCard.isPickable` is hard-coded `false` (`final`). `getPriority()`
returns `getEra().toNumber()` — events resolve in Era order, and
Sustentance's priority is its own Era number too, but
`EventStartController`/`Dashboard` always sort with Sustentance **last**
regardless of era (it is the only event whose effects depend on the
tribe state left by every other event). One subclass per
`EventCardType`, each implementing `activateEffect(players, listeners)`
and notifying the matching `DashBoardListener` callback:

- **`Hunt`** — each player gains food and prestige proportional to their
  Hunter count, boosted by any `HuntBoost` buildings. → `onHuntResolved`.
- **`Paintings`** (Pitture Rupestri) — compares each player's Artist
  count against a threshold: at or below it the player **loses**
  prestige, above it the player **gains** prestige per Artist. →
  `onPaintingsResolved`.
- **`Ritual`** (Rituale Sciamanico) — compares total Shaman star icons
  (including `ShamanDominance` bonuses). The player(s) with the most
  stars gain prestige (doubled by `RitualBoost` for a sole winner); the
  player(s) with the fewest lose prestige (blocked by `RitualShield`); a
  total tie applies **both** effects to everyone. → `onRitualResolved`.
- **`Sustentance`** (Sostentamento) — **always resolves last**: each
  player pays 1 food per tribe character, reduced by `Picker` characters
  and `DiscountSustentance` buildings; any character that cannot be fed
  costs the player a fixed prestige penalty instead of being removed. →
  `onSustentanceResolved`.

---

## 5. Controller Layer

### 5.1 `GameStateController` — central coordinator

Implements **three** interfaces:

- `ServerControllerApi` (`shared.match`) — every incoming match action
  (`handleColorChoice`, `handleTotemPlacement`, `handleCardPick[ByPosition]`,
  `handleExtraCardPick[ByPosition]`, `handleExtraTurnSkip`,
  `handleTurnEnd`, `handleNextRoundAck`). See
  [`docs/NETWORK_ARCHITECTURE.md` &sect;4.1](NETWORK_ARCHITECTURE.md#41-client--server-a-request).
- `PlayerListener` — forwards every `Player` change
  (`CHARACTER_ADDED`, `BUILDING_ADDED`, `FOOD_CHANGED`, `PRESTIGE_CHANGED`,
  `ENDGAME_BUILDING_EFFECT`) as a `NetworkResponse`.
- `DashBoardListener` — forwards every `Dashboard` change (`TOTEM_PLACED`,
  `TOTEM_RETURNED`, `LAST_POSITION_PENALTY`, row refresh events,
  `*_RESOLVED` event-resolution summaries, `NEW_ERA`, `GAME_ENDED`).

It owns the player list, the `Dashboard`, the shared `EventHandler`, and
one instance of each phase controller (constructed together in the
constructor, wiring callbacks between them — e.g.
`EventStartController` ↔ `RoundController` have a circular dependency
broken via `setRoundController` after both are constructed). It also
tracks cross-cutting match state that no single phase controller owns:
`gameEnded` (latched once, suppresses post-game auto-advance),
`suspended` (FA4 resilience, §8), and `pendingNextRoundAcks` (the
`NEXT_ROUND_ACK` gate, §6.4).

### 5.2 `EventHandler` — accumulator pattern

```java
eventHandler.addEvent("event", "CARD_PICKED");
eventHandler.addEvent("recipient", nickname);
eventHandler.addEvent("scope", "ROOM");
eventHandler.addEvent("card", card.getNormalName());
eventHandler.addEvent("cardView", CardViewBuilder.fromCard(card));
eventHandler.sendAllEvents();   // serialise + flush + clear
```

Convention: every event has an `"event"` field; directed events add
`"recipient"` (and usually `"scope"`), broadcasts omit both.
`sendAllEvents()` is a no-op if nothing was added since the last flush.
Three implementations exist:

- `EventHandlerImpl` — default, prints one JSON line per flush to
  `System.out`. Used by standalone runs and as the constructor default.
- `server.match.GameEventAccumulator` — production: translates each
  flushed map into a `NetworkResponse` and routes it through
  `ServerMatchEventBroadcaster`/`LobbyBroadcaster`.
- `testutil.RecordingEventHandler` — test double: records every flushed
  map for assertions (see [`docs/TESTING.md`](TESTING.md)).

### 5.3 Card / `OfferCard` resolution

Clients never reference model objects directly. `GameStateController`
resolves wire identifiers before delegating:

- `handleTotemPlacement` — `resolveOfferCard(chosenOffer)` finds the
  `OfferTrace` tile with the same `letterOrder` as the client-sent stub
  and passes **that** instance on, because `Dashboard#placeTotem` mutates
  the object inside the trace.
- `handleCardPickByPosition`/`handleExtraCardPickByPosition` —
  `resolveByPosition(fromUpperRow, position)` indexes
  `getUpperRowTotal()`/`getLowerRowTotal()` by the 1-based position shown
  to the player; returns `null` (→ `ERROR` event) if out of range.
- `handleCardPick`/`handleExtraCardPick` — `resolveCard(card,
  fromUpperRow)` re-finds the same object by identity (`==`) in the
  dashboard rows; used by test entry points that already hold a real
  model reference.

---

## 6. Phase State Machine

```text
PreparationController            (once, before clients can act)
   │ build Dashboard + tribal deck + initial rows + building decks + players
   ▼
GameStartController
   │ handleColorChoice × playerCount  →  placeTotemRandomly()
   │   - shuffles players, seeds the turn-order tile, distributes starting food
   │   - GAME_STARTED, then PLACE_YOUR_TOTEM to the first player
   ▼
┌─ RoundController.startPlacementRound()        Phase 1: totem placement ─┐
│  leaderboard order; online → PLACE_YOUR_TOTEM, offline → auto-place     │
└────────────────────────────────────────────────────────────────────────┘
   ▼ (ALL_TOTEMS_PLACED)
┌─ RoundController Phase 2: pick + return action ──────────────────────────┐
│  fixed offer-track order ("actionOrder"); per player:                    │
│    YOUR_TURN → handleCardPick[ByPosition]* → handleTurnEnd → returnTotem │
│  then ExtraTurn buildings checked (RoundController.checkExtraTurns)      │
└────────────────────────────────────────────────────────────────────────┘
   ▼ (onRoundEnded → GameStateController.onAllPicksDone)
   ├─ deck NOT empty, lower row has events
   │     → EventStartController.resolveAndPause()  ──┐
   ├─ deck NOT empty, lower row has NO events          │  NEXT_ROUND_ACK gate
   │     → proceedToNextRound() directly               │  (every online player)
   └─ deck IS empty (final round)                      │
         → Dashboard.resolveFinalRoundEvents() ───────┘
              → EndGameController.handle() (if no online players to ack)
   ▼ (after every online player's NEXT_ROUND_ACK)
EventStartController.proceedToNextRound()
   │ RoundController.resetForNewRound()
   ▼
ChangeDashboardController.handle()
   │ discardLowerRow → moveUpperToLower → refillUpperRow → checkAndHandleNewEra
   │ if deck now empty: latch lastRefillDone (final round still plays in full)
   ▼
onNewRoundReady()  →  back to RoundController.startPlacementRound()
```

### 6.1 Preparation — `PreparationController`

`prepareState()` builds, in order: the `Dashboard` (offer track +
leaderboard sized for `playerCount`, via `DashboardFactory.create`); the
tribal deck (`CardFactory.buildTribalDeck`, injected via
`setTribalDeck`); the initial lower row (`playerCount + 1` cards via
`refillLowerRow`) and upper row (`playerCount + 4` via `refillUpperRow`
— sizes come from `default.lower.row`/`default.upper.row` config keys);
the building decks (`CardFactory.buildBuildingDecks`, Era I placed
immediately on the upper row by `setBuildingDecks`); and the player list
(`CardFactory.buildPlayers`, placeholder nicknames "Player1"… until
real nicknames are assigned). `broadcastSetup` then emits
`PREPARATION_COMPLETE` + `BOARD_ROWS_UPDATED`.

The split between `prepareState()` (build, no broadcast) and
`broadcastSetup()` (broadcast only) exists so the server can register the
new `GameStateController` in the room directory **between** the two
calls — otherwise a client's instant `COLOR_CHOICE` reply to
`PREPARATION_COMPLETE` could arrive before the controller exists. The
combined `prepare()` is test-only.

### 6.2 Game Start — `GameStartController`

Each player sends `COLOR_CHOICE`. Already-taken colours are rejected with
an `ERROR` to the requester; accepted choices get `COLOR_ASSIGNED`
(unicast) + `COLOR_TAKEN` (broadcast, with the running `assignedColors`
set). Once every player has a colour, `placeTotemRandomly()`:

1. Shuffles the player list and calls
   `Dashboard.initializeTurnOrderTile(shuffled)` — slot *i* of the
   leaderboard gets `shuffled[i]`'s colour, fixing the **first round's**
   placement order.
2. Distributes starting food via `STARTING_FOOD = [2, 3, 3, 4, 4]`: the
   1st player in turn order gets 2 food, 2nd and 3rd get 3, 4th and 5th
   get 4.
3. Broadcasts `OFFER_TILES_AVAILABLE` + `BOARD_ROWS_UPDATED` (so non-actor
   clients have offer-track/board state before the scene switches), then
   `GAME_STARTED` (with the full turn order), then `PLACE_YOUR_TOTEM` to
   the first player.

### 6.3 Round — `RoundController` + `PlayerController`

**Phase 1 (placement).** `getPlayersInTurnOrder` (leaderboard slot 0 →
last) determines the order. An online player gets `OFFER_TILES_AVAILABLE`
+ `PLACE_YOUR_TOTEM`; `handleTotemPlacement` validates it is their turn,
calls `PlayerController.placeTotem` (delegates to
`Dashboard.placeTotem` → `onTotemPlaced`), and advances. An **offline**
player is auto-placed on the first free tile (by letter order),
broadcasting `TURN_SKIPPED`, and added to `autoPlacedThisRound` — they
stay skipped for the *entire* round even if they reconnect mid-round, and
their totem returns to the **last** (malus) leaderboard slot.

**Phase 2 (action).** Once everyone has placed
(`placementsThisRound == players.size()`), `startPhase2()` broadcasts
`ALL_TOTEMS_PLACED`, refreshes the board/turn-order display, and captures
`actionOrder = getPlayersInOfferOrder(players)` — the offer-track
left-to-right order **at that moment**, fixed for the rest of the round.
For each player in turn:

1. `applyOfferTileFood` — only tile A grants food (3, in 5-player games).
2. `notifyYourTurn` — `YOUR_TURN` (food/prestige/`picksUpper`/`picksLower`/
   `tileLabel`) + `refreshPickableCards`.
3. Zero or more `handleCardPick`/`handleCardPickByPosition` calls, each
   validated against: is it this player's turn, has the tile-pick limit
   for that row been reached, is the card actually present in that row.
   `PlayerController.pickCard` dispatches on `card.isBuildingCard()` /
   `isCharacterCard()` (throwing `CardPickException` for anything else),
   applies the cost/effect, then `Dashboard.removeCard`.
4. `handleTurnEnd` — rejected if a **mandatory** Character pick is still
   outstanding on either row (`upperViolation`/`lowerViolation`).
   Otherwise `PlayerController.returnTotem` (applies the leaderboard slot
   bonus/malus, §3.4) and `TURN_ENDED`.

A turn also **auto-ends** (`shouldAutoEndTurn`) once no row has both a
remaining pick *and* a `isPickable` card for this player — Character picks
are mandatory, Buildings optional, Events never pickable.

Offline players in `actionOrder` are silently skipped
(`TURN_SKIPPED`, `reason: "disconnected"`) without consuming a turn slot
in the UI. After the last action, `endActionPhase()` returns every
skipped player's totem to a malus slot
(`returnTotemToLastSlot`/`returnSkippedTotems`), refreshes the turn-order
display, then `checkExtraTurns()`: every online player's buildings get a
chance to call `extraPickCard` (only `ExtraTurn` does anything); if one
fires, `RoundController.startExtraTurnAction` sends `EXTRA_TURN_ACTION`
and grants 1 upper-row pick, and the round pauses for
`handleExtraCardPick`/`handleExtraTurnSkip` before calling
`onRoundEnded.execute()`.

### 6.4 Event Resolution & the `NEXT_ROUND_ACK` gate

`GameStateController.onAllPicksDone()` (the `onRoundEnded` callback)
branches on board state:

- **Deck empty (final round)** — `Dashboard.resolveFinalRoundEvents`
  resolves **every visible event, upper and lower** (rulebook: the final
  round always plays out in full). If there was anything to resolve,
  `RESOLVING_ROUND_EVENTS` is broadcast first.
- **Deck not empty, lower row has events** —
  `EventStartController.resolveAndPause()` broadcasts
  `RESOLVING_ROUND_EVENTS` and calls `Dashboard.resolveEvents` (lower row
  only, in `EventCard.getPriority()` order, Sustentance last).
- **Deck not empty, no lower-row events** — skip straight to
  `proceedToNextRound()`; there is nothing for clients to review, so
  blocking on an ack would just stall the game.

In the first two cases, `pendingNextRoundAcks` is filled with every
**online** player's nickname and `NEXT_ROUND_ACK_PENDING` is broadcast
(with the still-pending set). Each `handleNextRoundAck(nickname)` removes
that player; once the set is empty, either `EndGameController.handle()`
(final round) or `EventStartController.proceedToNextRound()` (normal
round) runs. If the set is empty from the start (nobody online, or
nothing to resolve and a player just disconnected mid-wait), the same
transition fires immediately.

### 6.5 Dashboard Refresh & Era Transition — `ChangeDashboardController`

`proceedToNextRound()` first calls `RoundController.resetForNewRound()`
(clears all Phase 1/2 counters and `actionOrder`), then
`ChangeDashboardController.handle()`:

1. `discardLowerRow()` — discards the lower row's characters + events
   (buildings on the lower row are untouched).
2. `moveUpperToLower()` — only if the lower row is now empty: the whole
   upper character/event row slides down.
3. `refillUpperRow(players.size())` — draws back up to
   `players.size() + default.upper.row` from the tribal deque.
4. `checkAndHandleNewEra()` — if the highest `Era` now visible on the
   upper row increased, and the new era `requiresBuildingUpdate()` (Era
   II or III), `setBuildingUpperRowAndLowerRow()` slides the building rows
   (capturing `lastDiscardedBuildings`/`lastMovedToLowerBuildings` for the
   `NEW_ERA` broadcast) and fires `onNewEraStarted`.
5. If the deque is now empty, `lastRefillDone` latches `true` and
   `isFinalRound: true` is added to `ROUND_STARTED` — but the round is
   **played normally** with whatever this last refill produced; end-game
   detection happens at the *next* `onAllPicksDone` (§6.4, deck-empty
   branch). Once latched, `handle()` becomes a no-op (guards against a
   stray post-game call).
6. `onNewRoundReady.run()` → `GameStateController.onNewRoundReady` →
   broadcasts `NEW_ROUND_READY` and calls
   `RoundController.startPlacementRound()`.

### 6.6 End Game — `EndGameController`

Runs once, when the final round's `pendingNextRoundAcks` empties (or
immediately if nobody was online to ack). See [§7.2](#72-end-of-game-scoring)
for the scoring algorithm. After computing `finalScores` it: calls
`listener.onGameEnded(finalScores)` (latches `gameEnded` on
`GameStateController` so a post-game disconnect cannot re-trigger this
phase); persists one `GameResult` per player via `ResultRepository`
(`server.db`; `NoOpResultRepository` if no DB is configured); broadcasts
`LEADERBOARD_RESULT` (global ranking + each player's own rank, **before**
`GAME_ENDED` so the client's end-game screen has the leaderboard ready);
broadcasts `GAME_ENDED` (`winners` + per-player `scores`); and finally
runs the `onComplete` callback wired by `setOnGameCompletedCallback`
(server-side room cleanup).

---

## 7. Scoring Rules

### 7.1 During play

- **Picks** — Building picks deduct `getEffectiveCost(card)` from food
  immediately (`Player.addBuildingCard`); Character picks are free but
  may trigger an immediate effect (e.g. Hunter meal bonus).
- **Totem return** — leaderboard slot bonus/malus, §3.4.
- **Event resolution** (§4.4 / §6.4) — Hunt (food + prestige), Ritual
  (prestige swing), Paintings (prestige swing), Sustentance (food cost,
  prestige penalty for unfed characters) — applied to every player each
  time events resolve.

### 7.2 End-of-game scoring

`EndGameController.handle()` calls `Player.calculateEndGamePrestige()`
for every player and **adds** the result to their running prestige
(`addPrestige`, so `PRESTIGE_CHANGED` fires once more before `GAME_ENDED`).
The total is:

1. **Constructors** — each contributes its printed end-game prestige
   (`CharacterCard.getEndGamePrestige`).
2. **Inventors** — `inventorCount × distinctIconCount`, where both counts
   come from the non-null `InventorIcon` values across the tribe.
3. **Artists** — `(artistCount / 2) × painting.prestige.per.couple`
   (config key, default `10`) — 10 prestige per **pair** of Artists,
   integer division (an odd Artist out scores nothing extra).
4. **Buildings** — each building's `calculateEndGamePrestige(player)`;
   the base implementation returns the printed `basePrestige`, and
   end-game-effect buildings (`Ending6Character`, `EndingBoost`,
   `EndingCharacters`, `SetEndingPoints`) add their own contribution. Each
   call also fires `onEndGameBuildingEffectComputed` so the client can
   show *why* the score changed.

**Winner determination** (`EndGameController.handle`): the player(s) with
the **maximum final prestige** are `topScorers`; among those, the
player(s) with the **maximum food** are the `winners`. Ties at both steps
produce a **shared victory** — `winners` can contain more than one
nickname.

---

## 8. Resilience: Disconnect, Reconnect, Suspension

`GameStateController` exposes the hooks the server's connection-lifecycle
handler calls (see
[`docs/NETWORK_ARCHITECTURE.md` &sect;8.1](NETWORK_ARCHITECTURE.md#81-connection-loss)):

- **`markDisconnected(nickname)`** — sets `Player.online = false`. If the
  game has already ended, or the match is `suspended`, it does nothing
  further (the round flow is paused, not advanced). If the player owed a
  `NEXT_ROUND_ACK`, it is treated as an implicit ack (removed from
  `pendingNextRoundAcks`, possibly triggering the round/end-game
  transition). Otherwise it calls `RoundController.onPlayerDisconnected`,
  which auto-places (Phase 1) or auto-ends-and-returns-to-last-slot
  (Phase 2) so the round never stalls on input that will never arrive —
  see §6.3.
- **`markReconnected(nickname)`** — sets `Player.online = true`. The
  player is **not** retroactively un-skipped for a round already in
  progress (`autoPlacedThisRound`/`isSkippedThisRound` still apply).
- **`sendReconnectSnapshot(nickname)`** — sends a unicast
  `GAME_STATE_SNAPSHOT` (every player's resources/tribe, both rows, turn
  order, offer tiles, current era/round/actor, `pendingNextRoundAcks`, and
  a derived `interactionState`: `GAME_ENDED` / `SUSPENDED` /
  `WAITING_NEXT_ROUND_ACK` / `WAITING` / `TURN_ACTION` / `PLACE_TOTEM`).
  Because the event carries no `scope: ROOM`, only the reconnecting
  connection receives it.
- **`setSuspended(boolean)`** / **`resendCurrentPrompt()`** — when a room
  with too few online players is suspended and later resumed, the latter
  re-sends whatever prompt (`YOUR_TURN` or `PLACE_YOUR_TOTEM`) the current
  actor is owed, via `RoundController.resendCurrentPrompt`, so a resumed
  match never leaves the active player without their prompt.

---

## 9. Factories & Setup Data

- **`JsonLoader`** reads `/cards/characters.json`, `/cards/buildings.json`,
  `/cards/events.json` and delegates each entry to the matching
  type-enum-dispatching factory (`CharacterFactory`, `BuildingFactory`,
  `EventFactory`) to build the concrete `Card` subclass instances.
- **`CardFactory.buildTribalDeck(playerCount)`** — loads characters
  (filtered by `CharacterCard.isAvailableFor(playerCount)`) and events,
  buckets both by `Era` (`I`/`II`/`III` together, `X` separately),
  shuffles each Era bucket independently, and concatenates
  `era1 + era2 + era3 + finalEventsEraX` — so the two Final Event cards
  are guaranteed to be the last two cards drawn.
- **`CardFactory.buildBuildingDecks(playerCount)`** — loads all buildings,
  groups by `Era`, and for each of Era I/II/III shuffles the pool and
  takes a player-count-dependent quantity from `BUILDING_CARD_COUNTS`
  (e.g. 2 players → 1/2/3 buildings for Era I/II/III; 5 players →
  2/3/5). Throws `IllegalStateException` if the JSON doesn't contain
  enough buildings of some Era for the configured counts.
- **`CardFactory.buildPlayers(playerCount)`** — returns `playerCount`
  `Player`s named `"Player1"…"PlayerN"` with `color = null`; real
  nicknames are assigned later (`PreparationController.assignNicknames`
  or directly by the network layer), and colours during
  `GameStartController` (§6.2).
- **`DashboardFactory.create(playerCount)`** builds the empty `Dashboard`
  shell: `buildLeaderboard` (§3.4 table) and `buildOfferTrace` (§3.3
  table, filtered by `minPlayers`), with empty rows/decks for
  `PreparationController` to fill.
