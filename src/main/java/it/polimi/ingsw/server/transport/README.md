# server.transport

Server-side network transports.

Pure I/O layer: each subpackage decodes bytes/RPC calls into
`NetworkRequest` envelopes and forwards them to
`server.middleware.ServerRequestDispatcher`. No business logic lives
here.

- `ServerTransport` (interface) — contract for every server-side
  transport.
- `tcp/TcpServerTransport` — line-delimited JSON over TCP.
- `tcp/TcpClientSession` — per-connection read loop and write sink,
  plus PING/PONG heartbeat.
- `rmi/RmiServerTransport` — Java RMI exposing `RemoteServerApi`.
