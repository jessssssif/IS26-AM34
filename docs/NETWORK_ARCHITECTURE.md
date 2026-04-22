# MESOS Network Architecture

This document provides a comprehensive technical overview of the networking engine powering the MESOS digital board game. Designed for extensibility and robustness, the architecture supports multi-transport communication, real-time game state synchronization, and strict separation of concerns.

---

## 1. Architectural Philosophy

The MESOS networking layer is built upon four core pillars:

1.  **Transport Agnosticism:** The application logic is decoupled from the underlying transport protocol (TCP or RMI). Switching or adding transports requires zero changes to the game or lobby logic.
2.  **Event-Driven Communication:** The server pushes state updates to clients via a "Virtual View" pattern, ensuring all participants receive timely notifications of game events.
3.  **Strict MVC Separation:** The client-side is divided into a lightweight View (CLI or GUI), a local Model (state cache), and a Controller that routes network commands.
4.  **Scalable Room Management:** A centralized lobby system manages game lifecycles, from room creation and player matchmaking to active match orchestration.

---

## 2. System Overview

MESOS employs a classic **Client-Server** architecture. The server acts as the "Source of Truth" for game logic, while clients provide an interface for user interaction and visualization.

### High-Level Component Map

```text
it.polimi.ingsw
  ├── shared      # Protocol definitions, DTOs, and transport-agnostic interfaces
  ├── server      # Connection handling, room management, and game orchestration
  ├── client      # View implementations, event dispatching, and local state management
  └── game        # Core domain logic (Model and State Controllers)
```

---

## 3. The Communication Protocol

All communication between client and server is encapsulated in two primary envelopes defined in `it.polimi.ingsw.shared.protocol`.

### 3.1 `NetworkRequest` (Client → Server)
A standardized command envelope containing:
- **Action:** The intended operation (e.g., `CREATE_ROOM`, `PICK_CARD`).
- **Nickname:** Identity of the sender.
- **RoomId:** Target identifier for room-scoped operations.
- **Payload:** Command-specific data (JSON-compatible).

### 3.2 `NetworkEvent` (Server → Client)
An asynchronous notification envelope containing:
- **EventType:** The nature of the update (e.g., `TURN_STARTED`, `PLAYER_JOINED`).
- **Recipient:** Target nickname (null for broadcasts).
- **Payload:** Typed Data Transfer Objects (DTOs) representing the new state.

---

## 4. Server-Side Architecture

The server handles high-level coordination through several specialized components:

### 4.1 Connection Registry
The `ServerConnectionRegistry` tracks all active sessions. It maps logical identities (Nicknames) to physical transport sinks (`ClientEventSink`), allowing the server to push events to specific players regardless of whether they are connected via TCP or RMI.

### 4.2 Room Management
- **`ServerRoomDirectory`:** Manages the global list of active and pending game rooms.
- **`GameRoomContext`:** Encapsulates the runtime state of a single room, including player readiness, host status, and the transition from Lobby to Game mode.

### 4.3 Virtual View
The `ServerVirtualView` is a key architectural bridge. It implements the `VirtualView` interface, converting internal game engine events into `NetworkEvent` envelopes and dispatching them to the correct recipients.

---

## 5. Client-Side Architecture

The client is designed to be "thin," delegating most logic to the server while maintaining a responsive local state.

### 5.1 Event Dispatcher
The `ClientEventDispatcher` acts as the entry point for all incoming server events. It identifies whether an event pertains to the Lobby or an active Match and routes it to the corresponding **View Adapter**.

### 5.2 View Adapters
Adapters (Lobby and Match) implement the shared interface contracts. Their role is to:
1. Update the local `ClientModel` (cache).
2. Trigger a re-render of the `ClientView` (UI).

### 5.3 Decoupled Views
The `ClientView` interface allows for multiple UI implementations. Currently, a `CliClientView` is provided, but the architecture is ready for a JavaFX-based GUI without modifications to the networking or logic layers.

---

## 6. Transport Layer Implementations

MESOS supports two transport mechanisms concurrently, enabling flexibility in different network environments.

### 6.1 RMI (Remote Method Invocation)
- **Advantages:** Native Java object serialization, simplified method-call semantics.
- **Implementation:** Uses `RemoteServerApi` and `RemoteClientCallback` for bidirectional communication.

### 6.2 TCP (Transmission Control Protocol)
- **Advantages:** High compatibility, lower overhead.
- **Implementation:** Uses a custom `TcpMessageCodec` to serialize protocol envelopes into JSON-line format over persistent socket connections.

---

## 7. Lifecycle & Flow

### 7.1 Match Lifecycle
1. **Lobby Phase:** Players connect, list rooms, and join a session. The `LobbyService` manages player readiness.
2. **Initialization:** Once the host starts the game, the server instantiates a `GameStateController` and binds it to the `GameRoomContext`.
3. **Game Phase:** Clients submit actions via `ServerControllerApi`. The server validates moves and broadcasts updates via `VirtualView`.
4. **Teardown:** Upon game completion, results are calculated, and the room is closed or returned to the lobby state.

