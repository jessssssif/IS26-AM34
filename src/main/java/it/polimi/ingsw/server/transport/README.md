# server.transport

Server-side network transports.

## What lives here

- **`ServerTransport`** — the contract every server transport
  implements. Defines lifecycle (`start`/`stop`), connection
  registration, and request entry-points. This file is **transport
  agnostic** by design: nothing here knows about sockets or RMI.
- **`tcp/`** — TCP transport: socket accept loop, line-delimited JSON
  read loop, per-connection `TcpClientSession`.
- **`rmi/`** — RMI transport: registry binding, remote object
  exposure, RMI-specific connection ids.

## Common dispatch

Both `TcpServerTransport` and `RmiServerTransport` are *thin*: once
they have decoded an incoming request into a `NetworkRequest`, they
delegate it to the same `server.middleware.ServerRequestDispatcher`.
There is no transport-specific business logic.
