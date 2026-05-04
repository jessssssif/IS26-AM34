# client.middleware

Client-side middleware: the layer between the views and the wire.

## What lives here

- **`AbstractServerProxy`** — common base class that builds every
  outbound `NetworkRequest` envelope. Subclasses only have to declare
  *how* the envelope reaches the server.
- **`tcp/TcpServerProxy`** — TCP-specific glue: wraps a
  `TcpClientTransport`.
- **`rmi/RmiServerProxy`** — RMI-specific glue: wraps an
  `RmiClientTransport`.

## Naming and direction

`*ServerProxy` is the **client-side** facade for outbound calls
(the client *talking to* the server). It is always called from the
controllers, never from the views directly.

## Why two sub-packages

The transport-specific proxies stay isolated in `tcp/` and `rmi/`
sub-packages so anything in the parent package — i.e.
`AbstractServerProxy` — is provably common to both transports. If a
new transport were added (e.g. WebSocket), it would live in a new
`websocket/` sub-package next to these two, without touching anything
in the common layer.
