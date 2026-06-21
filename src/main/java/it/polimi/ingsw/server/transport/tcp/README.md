# server.transport.tcp

TCP server transport. Accepts sockets, decodes lines, forwards to the
shared `ServerRequestRouter`.

- `TcpServerTransport` — accept loop + per-connection wiring.
- `TcpClientSession` — per-connection state and heartbeat.
