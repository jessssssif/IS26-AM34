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
| `--db-user U` | DB user (overrides `db.user` in `config.properties`) |
| `--db-password P` | DB password (overrides `db.password` in `config.properties`) |

### Client
Interactive bootstrap for connection and nickname.
```bash
mvn exec:java -Pclient [-Dexec.args="--tcp|--rmi --host <IP> --port <N> --nickname <NAME>"]
```

## Database setup (FA1)

The leaderboard is **optional** — the server runs fine without a database, results just won't be persisted. To enable it you need a **MySQL** or **PostgreSQL** instance reachable from the server. Defaults in `config.properties`:

```properties
db.enabled=true
db.url=jdbc:mysql://localhost:3306/mesos
db.user=mesos
db.password=mesos
```

The application **auto-creates the `game_results` table** on first run (`CREATE TABLE IF NOT EXISTS` with the right dialect for MySQL / MariaDB / PostgreSQL). The operator only needs to provision a database + a user with `CREATE TABLE` privilege.

### First-time setup — MySQL

Connect as `root` (or any account with `CREATE DATABASE` and `CREATE USER` rights) and run once:

```
CREATE DATABASE mesos;
CREATE USER 'mesos'@'localhost' IDENTIFIED BY 'mesos';
GRANT ALL PRIVILEGES ON mesos.* TO 'mesos'@'localhost';
FLUSH PRIVILEGES;
```

Then start the server. At boot you'll see one of:

```
[DB] Schema bootstrap OK — table game_results ready.
[DB] Schema bootstrap failed: <reason> — game results will not be persisted until this is fixed.
```

The first means everything is wired and the next match will populate the table.

### First-time setup — PostgreSQL

```
CREATE DATABASE mesos;
CREATE USER mesos WITH PASSWORD 'mesos';
GRANT ALL PRIVILEGES ON DATABASE mesos TO mesos;
\c mesos
GRANT ALL ON SCHEMA public TO mesos;
```

Then point the server at it via `db.url=jdbc:postgresql://localhost:5432/mesos` (or pass `--db-url` on the CLI) and start.

### Verifying

After at least one match has ended, from any SQL client (MySQL Workbench, DBeaver, IntelliJ DB tool, the `mysql` / `psql` CLI):

```
SELECT * FROM game_results;
```

You should see one row per player per finished game. The same data is what the in-game `show leaderboard` command prints client-side.

## Development
- `mvn compile`: Build source code.
- `mvn test`: Execute the integration and unit test suite.
- `mvn package`: Generate the application JAR.
