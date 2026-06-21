# client.transport

Low-level network transports on the client side.

- `ClientTransport` (interface) — contract for sending requests and
  receiving server-pushed events.
- `ClientEventRouter` — decodes inbound `NetworkResponse`s and routes them
  to the right `EventApplier` (lobby or match).
- `tcp/TcpClientTransport` — line-delimited JSON over a TCP socket.
- `rmi/RmiClientTransport` — Java RMI bidirectional callbacks.

Higher layers never use this package directly: they go through the
`client.middleware.VirtualServer` family, which is where envelope
construction lives.
