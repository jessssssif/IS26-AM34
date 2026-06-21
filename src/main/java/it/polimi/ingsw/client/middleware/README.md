# client.middleware

Client-side middleware: the layer between the views and the wire.

## What lives here

- **`VirtualServerImpl`** — the only implementation of
  `it.polimi.ingsw.shared.protocol.VirtualServer`. Builds every outbound
  `NetworkRequest` envelope (verb, nickname, optional `roomId`, payload
  map) and delegates the actual send to a `ClientTransport` it received
  through the constructor. The transport (TCP, RMI, ...) is chosen by
  the bootstrap.

## Naming and direction

`VirtualServer` is the **client-side** facade for outbound calls
(the client *talking to* the server). It is always called from the
controllers, never from the views directly.

## Adding a new transport

Implement `it.polimi.ingsw.client.transport.ClientTransport` for the new
protocol (WebSocket, gRPC, ...), then in the bootstrap pass an instance
of it to `new VirtualServerImpl(...)`. Nothing in this package needs to
change.
