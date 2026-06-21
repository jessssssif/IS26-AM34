# client.bootstrap

Client startup/wiring entrypoints.

- **`ClientMain`** — CLI entry point. Parses launch arguments
  (`--cli`/`--gui`, `--tcp`/`--rmi`, `--host`, `--port`, `--nickname`),
  composes the handler layer, lobby/match models, controllers, and
  adapters, and either runs the CLI command loop or hands off to
  `JavaFXApp`.
- **`JavaFXApp`** — JavaFX entry point (`extends Application`). Hosts
  the primary `Stage` and exposes the static scene-switching helpers
  used by the GUI controllers. Parses the same launch arguments as
  `ClientMain` and forwards them to the Connection scene so the
  user can land on a pre-filled form (TCP/RMI dropdown, host,
  nickname).
