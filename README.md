# Mesos

Mesos is a JavaFX application designed to offer a digital implementation of the board game "Mesos", owned by "Cranio Creations". The project as of now is in its early stages, with the main focus on setting up the development environment and establishing a solid foundation for future development.

## Game Domain Summary (for development)

This project models a 10-round card-drafting game where players:
- place Totems on an Offer Track,
- resolve card/resource actions in Offer order,
- manage Food and Prestige Points (PP),
- build tribes (Character cards) and structures (Building cards),
- resolve Events at round end.

From an implementation perspective, core mechanics to keep in mind are:
- round/phase sequencing,
- turn-order updates through Totem placement,
- row management (Upper/Lower rows + refill),
- event resolution order (Sustenance last),
- end-game scoring from Characters and Buildings.


## Development Setup (Maven)

This repository is in active development.

### Prerequisites
- JDK 11+ installed
- Maven 3.8+ installed

### Common commands

```bash
# compile sources
mvn compile

# run tests
mvn test

# package into a fat JAR
mvn package

# run the JavaFX app (general entry point)
mvn clean javafx:run
```

Use `mvn test` frequently during development, and run `mvn package` before opening large PRs to catch integration/build issues early.

### Running the server

```bash
# defaults: TCP on 12345 + RMI on 1099, DB disabled
mvn exec:java -Pserver

# custom ports
mvn exec:java -Pserver -Dexec.args="--tcp-port 9000 --rmi-port 1100"

# TCP only
mvn exec:java -Pserver -Dexec.args="--tcp-only"

# RMI only
mvn exec:java -Pserver -Dexec.args="--rmi-only"

# with DB leaderboard (MySQL)
mvn exec:java -Pserver -Dexec.args="--db-url jdbc:mysql://localhost:3306/mesos --db-user mesos --db-password mesos"

# with DB leaderboard (PostgreSQL)
mvn exec:java -Pserver -Dexec.args="--db-url jdbc:postgresql://localhost:5432/mesos --db-user mesos --db-password mesos"
```

#### Server flag reference

| Flag | Default | Description |
|------|---------|-------------|
| `--tcp-port N` | `12345` | TCP listen port |
| `--rmi-port N` | `1099` | RMI registry port |
| `--rmi-host H` | auto | Override advertised RMI IP |
| `--tcp-only` | — | Disable RMI handler |
| `--rmi-only` | — | Disable TCP handler |
| `--db-url U` | from config | JDBC URL (also enables DB if omitted from config) |
| `--db-user U` | from config | DB username |
| `--db-password P` | from config | DB password |

> **NB:** Replace `localhost` with the actual IP address of the machine running the database. `--db-user` and `--db-password` must match the credentials configured on that machine's MySQL/PostgreSQL installation.

On startup the server prints the address it will advertise to RMI clients:
```
[Server] RMI hostname: 192.168.1.100
[Server] RMI port 1099
[Server] TCP port 12345
```

If the machine has multiple network interfaces and the wrong one is picked, override with:
```bash
mvn exec:java -Pserver -Dexec.args="--rmi-host 192.168.1.100"
```

### Running the client

```bash
# interactive prompt (asks protocol, host, port, nickname)
mvn exec:java -Pclient

# TCP, explicit host
mvn exec:java -Pclient -Dexec.args="--tcp --host 192.168.1.100 --port 12345 --nickname Alice"

# RMI, explicit host
mvn exec:java -Pclient -Dexec.args="--rmi --host 192.168.1.100 --port 1099 --nickname Alice"
```
nb. nickname, port, and host address are all optional flags. If not provided, the CLI will ask by itself the user for them.

#### Client flag reference

| Flag | Default | Description |
|------|---------|-------------|
| `--tcp` | (default) | Use TCP transport |
| `--rmi` | — | Use RMI transport |
| `--host H` | `localhost` | Server hostname or IP |
| `--port P` | `12345` (TCP) / `1099` (RMI) | Server port |
| `--nickname N` | `Player_<random>` | Player display name |

### Cross-machine setup (two physical machines)

The server accepts **both TCP and RMI connections simultaneously** by default. Each client independently chooses which protocol to use — they all end up in the same lobby and game.

```bash
# Machine A — server (starts both TCP on 12345 and RMI on 1099)
mvn exec:java -Pserver

# Machine B — client via TCP
mvn exec:java -Pclient -Dexec.args="--tcp --host <Machine-A-IP> --nickname Player1"

# Machine C — client via RMI (same server, different protocol)
mvn exec:java -Pclient -Dexec.args="--rmi --host <Machine-A-IP> --nickname Player2"
```

The server prints its RMI hostname and both ports on startup — use that IP as `<Machine-A-IP>`. If you need to find the server machine's IP manually, run `ifconfig` (macOS/Linux) or `ipconfig` (Windows).

> **Firewall note:** TCP needs only port 12345 open on the server. RMI needs port 1099 plus a range of ephemeral ports for remote object callbacks — on most LANs this works without extra configuration. If you only want to expose one protocol, use `--tcp-only` or `--rmi-only`.

## Team Guidelines

Quick link to the development guides and workflow.

- [WORKFLOW.md](docs/WORKFLOW.md) for team process
- [Javadoc](docs/javadoc/index.html) (once generated)

## Team Notes
