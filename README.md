# Mesos

Digital implementation of the "Mesos" board game by Cranio Creations. Distributed client-server system using the MVC pattern with support for TCP and RMI.

## Features
- **Full Ruleset**: Implements all Era-based card drafting, Event resolution, and complex scoring.
- **Dual Transport**: Parallel support for Socket (TCP) and RMI communication.
- **Resilience (FA4)**: Session recovery ("zombie" sessions) and match suspension logic.
- **Persistence (FA1)**: Database-backed global leaderboards via stored procedures.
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

The leaderboard is **optional** — the server runs fine without a database, results just won't be persisted. To enable it you need a **MySQL 8+** instance reachable from the server (8+ is required because the ranking procedure uses `RANK() OVER`). Defaults in `config.properties`:

```properties
db.enabled=true
db.url=jdbc:mysql://localhost:3306/mesos
db.user=mesos
db.password=mesos
```

The schema (table `game_results` + stored procedures `sp_save_result`, `sp_get_ranking`) lives in `src/main/resources/db/schema.sql` and must be installed **once** before starting the server — the Java code only invokes procedures via JDBC, it never issues DDL.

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

The official `mysql:8` image processes `MYSQL_DATABASE` and `MYSQL_USER` / `MYSQL_PASSWORD` on first start: the `mesos` database is created and the `mesos` user is granted full privileges on it.

Verify the container is up:

```bash
docker ps
```

You should see `mesos-mysql` with port mapping `0.0.0.0:3306->3306/tcp`. MySQL takes 10–15 seconds to be ready the first time — wait for `ready for connections` in the logs:

```bash
docker logs -f mesos-mysql
```

Install the schema (once, after the container is ready):

```bash
# bash / Windows CMD
docker exec -i mesos-mysql mysql -umesos -pmesos mesos < src/main/resources/db/schema.sql

# PowerShell (no input redirection support)
Get-Content -Raw src\main\resources\db\schema.sql | docker exec -i mesos-mysql mysql -umesos -pmesos mesos
```

Lifecycle commands:

```bash
docker stop mesos-mysql    # stop the container (data persists)
docker start mesos-mysql   # restart with the same data
docker rm -f mesos-mysql   # destroy the container (data is lost)
```

Once the container is running and the schema is installed, start the server. Any finished match populates `game_results`.

### Alternative: existing MySQL instance

If you already have a MySQL server, connect as `root` (or any account with `CREATE USER` rights) and run once:

```
CREATE USER 'mesos'@'localhost' IDENTIFIED BY 'mesos';
GRANT ALL PRIVILEGES ON mesos.* TO 'mesos'@'localhost';
FLUSH PRIVILEGES;
```

Then install the schema (the `mesos` database is created by `schema.sql` itself):

```bash
mysql -u root -p < src/main/resources/db/schema.sql
```

### Verifying the install

```bash
docker exec -it mesos-mysql mysql -umesos -pmesos mesos -e "SHOW TABLES; SHOW PROCEDURE STATUS WHERE Db='mesos';"
```

Expected output: table `game_results`, procedures `sp_save_result` and `sp_get_ranking`.

## Database operations

All examples below assume the Docker container `mesos-mysql`. Drop the `docker exec` prefix (or replace it with your own client invocation) for a native MySQL install.

### Read data

```bash
# Last 10 saved entries
docker exec -it mesos-mysql mysql -umesos -pmesos mesos -e "SELECT * FROM game_results ORDER BY id DESC LIMIT 10;"

# Leaderboard via stored procedure (replace 2 with 3, 4 or 5 for matches of that size)
docker exec -it mesos-mysql mysql -umesos -pmesos mesos -e "CALL sp_get_ranking(2);"

# Stats by nickname
docker exec -it mesos-mysql mysql -umesos -pmesos mesos -e "SELECT nickname, COUNT(*) AS games, MAX(prestige) AS best_prestige FROM game_results GROUP BY nickname ORDER BY best_prestige DESC;"

# Row count
docker exec -it mesos-mysql mysql -umesos -pmesos mesos -e "SELECT COUNT(*) FROM game_results;"
```

The same leaderboard data is what the in-game `show leaderboard` command prints client-side.

### Manage data

```bash
# Wipe the table (keeps schema and procedures)
docker exec -it mesos-mysql mysql -umesos -pmesos mesos -e "TRUNCATE TABLE game_results;"

# Selective delete
docker exec -it mesos-mysql mysql -umesos -pmesos mesos -e "DELETE FROM game_results WHERE nickname='alice';"

# Reinstall schema (drops procedures if present, recreates them)
docker exec -i mesos-mysql mysql -umesos -pmesos mesos < src/main/resources/db/schema.sql
```

### Interactive shell

```bash
docker exec -it mesos-mysql mysql -umesos -pmesos mesos
```

Opens a `mysql>` prompt inside the container — `SHOW TABLES;`, `DESCRIBE game_results;`, free-form queries, `exit` to leave.

## Development

- `mvn compile`: Build source code.
- `mvn test`: Execute the integration and unit test suite.
- `mvn package`: Generate the application JAR.