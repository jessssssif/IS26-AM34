# Mesos

Digital implementation of the "Mesos" board game by Cranio Creations. Distributed client-server system using the MVC pattern with support for TCP and RMI.

## Features
- **Full Ruleset**: Implements all Era-based card drafting, Event resolution, and complex scoring.
- **Dual Transport**: Parallel support for Socket (TCP) and RMI communication.
- **Resilience (FA4)**: Session recovery ("zombie" sessions) and match suspension logic.
- **Persistence (FA1)**: Database-backed global leaderboards.
- **Interactive CLI**: State-aware command-line interface for game interaction.

## Execution

The application can be run either through Maven during development, or as a single fat jar produced by `mvn package`.

### Standalone jar

After `mvn package`, you get `target/am34-1.0.0.jar` — a single jar containing both client and server. The first argument picks the mode; everything after it is forwarded to the chosen entry point.

```bash
# Server (TCP on 12345, RMI on 1099 by default)
java -jar am34-1.0.0.jar server

# Client — interactive prompts for interface / protocol / host / nickname
java -jar am34-1.0.0.jar client

# Client with explicit flags — no interactive prompts
java -jar am34-1.0.0.jar client --gui --rmi --host localhost --port 1099 --nickname alice
java -jar am34-1.0.0.jar client --cli --tcp --host 192.168.1.10 --port 12345 --nickname bob
```

Running `java -jar am34-1.0.0.jar` with no arguments prints the usage hint. The server must be started **before** the client; otherwise the client fails fast with `RMI connect failed` after 10 seconds.

### Maven (development)

#### Server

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

#### Client

Interactive bootstrap for connection and nickname.

```bash
mvn exec:java -Pclient [-Dexec.args="--tcp|--rmi --host <IP> --port <N> --nickname <NAME>"]
```

## Database setup (FA1)

The leaderboard is **optional** — the server runs fine without a database, results just won't be persisted. To enable it you need a **MySQL** instance reachable from the server. Defaults in `config.properties`:

```properties
db.enabled=true
db.url=jdbc:mysql://localhost:3306/mesos
db.user=mesos
db.password=mesos
```

The application **auto-creates the `game_results` table** on first run (`CREATE TABLE IF NOT EXISTS`). The operator only needs to provision a database + a user with `CREATE TABLE` privilege.

### Quick start with Docker (recommended)

Start a MySQL container that matches the credentials in `config.properties`:

```bash
docker run --name mesos-mysql \
    -e MYSQL_ROOT_PASSWORD=root \
    -e MYSQL_DATABASE=mesos \
    -e MYSQL_USER=mesos \
    -e MYSQL_PASSWORD=mesos \
    -p 3306:3306 \
    -d mysql:8
```

The official `mysql:8` image processes `MYSQL_DATABASE` and `MYSQL_USER` / `MYSQL_PASSWORD` on first start: the `mesos` database is created and the `mesos` user is granted full privileges on it. No SQL setup needed.

Verify the container is up:

```bash
docker ps
```

You should see `mesos-mysql` with port mapping `0.0.0.0:3306->3306/tcp`. MySQL takes 10–15 seconds to be ready the first time — wait for `[Server] ready for connections.` in the logs:

```bash
docker logs -f mesos-mysql
```

Lifecycle commands:

```bash
docker stop mesos-mysql    # stop the container (data persists)
docker start mesos-mysql   # restart with the same data
docker rm -f mesos-mysql   # destroy the container (data is lost)
```

Once the container is running and ready, start the server. Any finished match populates `game_results`.

### Alternative: existing MySQL instance

If you already have a MySQL server, connect as `root` (or any account with `CREATE DATABASE` and `CREATE USER` rights) and run once:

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

### Verifying

After at least one match has ended, from any SQL client (MySQL Workbench, DBeaver, IntelliJ DB tool, the `mysql` CLI):

```
SELECT * FROM game_results;
```

You should see one row per player per finished game. The same data is what the in-game `show leaderboard` command prints client-side.

If you're using the Docker container, you can query directly without installing a SQL client:

```bash
docker exec -it mesos-mysql mysql -umesos -pmesos mesos -e "SELECT * FROM game_results;"
```

## Development

- `mvn compile`: Build source code.
- `mvn test`: Execute the integration and unit test suite.
- `mvn package`: Generate the application JAR.