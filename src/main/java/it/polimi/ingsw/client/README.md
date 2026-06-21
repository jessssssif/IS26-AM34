# MESOS Client Module

## Sub-packages

- **`bootstrap`** — `ClientMain`, the composition root.
- **`transport`** — low-level `ClientTransport` and `ClientEventRouter`.
- **`middleware`** — `VirtualServer` implementations (Tcp/Rmi). The
  **only** place envelope construction happens client-side.
- **`lobby`** / **`match`** — controllers, models, event appliers.
- **`view`** — CLI / GUI views.

## Direction conventions

- `*Proxy`            — calls travelling **toward the server**.
- `*Transport`        — low-level connection.
- `*EventApplier`     — events arriving **from the server**.
- `*Controller`       — command surface used by the views.
