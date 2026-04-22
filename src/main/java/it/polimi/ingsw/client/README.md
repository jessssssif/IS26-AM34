# MESOS Client Module

The `client` module provides the user-facing interface for the MESOS game. It is designed with a strict separation between the view layer and the networking/logic layer, allowing for multiple UI implementations (CLI/GUI).

## Module Architecture

- **`view`**: UI abstractions and concrete implementations (e.g., `CliClientView`). This layer is responsible only for rendering state and gathering user input.
- **`lobby` & `match`**: Feature-specific logic containing local models (state cache), controllers for submitting actions, and view adapters for processing server events.
- **`handler`**: The network interface layer. It manages the connection lifecycle and dispatches incoming `NetworkEvent`s to the appropriate feature adapters.
- **`bootstrap`**: Initialization logic (`ClientMain`) that configures the selected transport and launches the chosen view.

## Design Patterns

- **View Adapter Pattern**: Converts generic network events into specific updates for the local model and UI.
- **Observer Pattern**: The UI observes the local model, ensuring it remains synchronized with the server's state.
