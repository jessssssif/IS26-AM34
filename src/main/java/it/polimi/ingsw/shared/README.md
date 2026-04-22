# MESOS Shared Module

The `shared` package defines the contract between the client and the server. It contains the protocol definitions, Data Transfer Objects (DTOs), and interfaces that ensure both sides of the distributed system speak the same language.

## Key Responsibilities

- **Protocol Definitions (`protocol`)**: Standardized `NetworkRequest` and `NetworkEvent` envelopes used across all transport layers (TCP/RMI).
- **Lobby Contracts (`lobby`)**: Interfaces and data structures for room management, matchmaking, and player readiness.
- **Match Contracts (`match`)**: Definitions for game actions (`ServerControllerApi`) and server-to-client notifications (`VirtualView`).
- **Transport Handlers (`handler`)**: Shared interfaces and codecs for transport-specific implementations.

## Architectural Constraints

- **Side-Neutrality**: This package must remain free of runtime logic specific to the client or the server.
- **Dependency Minimalism**: To keep the protocol lightweight, only essential dependencies (like Jackson for serialization) should be included here.
