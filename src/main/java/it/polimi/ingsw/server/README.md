# MESOS Server Module

The `server` module is the authoritative core of the MESOS ecosystem. It manages the lifecycle of game rooms, handles concurrent client connections via multiple transports, and ensures the integrity of the game state.

## Sub-Package Breakdown

- **`network`**: The orchestration layer. It manages the `ServerConnectionRegistry` (mapping players to network sinks), the `ServerRoomDirectory` (room lifecycle), and the `ServerVirtualView` bridge.
- **`lobby`**: Implementation of the `LobbyService`, handling room creation, player joining, and matchmaking logic.
- **`handler`**: Transport-specific implementations for TCP and RMI, responsible for decoding incoming requests and routing them to the appropriate services.
- **`bootstrap`**: The composition root (`ServerMain`) where all server components are wired together and initialized.

## Core Services

- **Authoritative Game Logic**: All game moves are validated here before being broadcast to clients.
- **Concurrency Management**: Handles multiple simultaneous matches and transport protocols in a thread-safe manner.
