# client.middleware.tcp

TCP-only middleware. The single class here is `TcpServerProxy`, which
delegates JSON-encoded requests to `client.transport.tcp.TcpClientTransport`.

Nothing in this package is reachable from the RMI flow.
