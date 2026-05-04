# client.middleware.rmi

RMI-only middleware. The single class here is `RmiServerProxy`, which
delegates remote calls to `client.transport.rmi.RmiClientTransport`.

Nothing in this package is reachable from the TCP flow.
