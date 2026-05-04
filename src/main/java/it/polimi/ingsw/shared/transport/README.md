# shared.transport

Wire-format definitions shared by client and server.

- `tcp/TcpMessageCodec` — JSON line codec used by both TCP transports.
- `rmi/RemoteServerApi` — server-side RMI interface clients call.
- `rmi/RemoteClientCallback` — client-side RMI interface the server
  invokes to push events.
- `rmi/RmiHeartbeatManager` — server-side scheduler for PING/PONG
  health checks over RMI.
