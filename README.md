# Mesos

Digital implementation of the "Mesos" board game by Cranio Creations. Distributed client-server system using the MVC pattern with support for TCP and RMI.

## Features
- **Full Ruleset**: Implements all Era-based card drafting, Event resolution, and complex scoring.
- **Dual Transport**: Parallel support for Socket (TCP) and RMI communication.
- **Resilience (FA4)**: Session recovery ("zombie" sessions) and match suspension logic.
- **Persistence (FA1)**: Database-backed global leaderboards.
- **Interactive CLI**: State-aware command-line interface for game interaction.

## Execution

### Server
Starts both TCP (12345) and RMI (1099) listeners by default.
```bash
mvn exec:java -Pserver [-Dexec.args="--tcp-port 12345 --rmi-port 1099 --db-url <URL>"]
```
| Flag | Description |
|------|-------------|
| `--tcp-port N` | TCP listen port (default: 12345) |
| `--rmi-port N` | RMI registry port (default: 1099) |
| `--rmi-host H` | Override advertised RMI IP |
| `--tcp-only` / `--rmi-only` | Disable specific transport |
| `--db-url U` | JDBC URL for leaderboard persistence |

### Client
Interactive bootstrap for connection and nickname.
```bash
mvn exec:java -Pclient [-Dexec.args="--tcp|--rmi --host <IP> --port <N> --nickname <NAME>"]
```

## Development
- `mvn compile`: Build source code.
- `mvn test`: Execute the integration and unit test suite.
- `mvn package`: Generate the application JAR.
