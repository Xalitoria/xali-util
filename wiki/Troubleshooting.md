# Troubleshooting

Common failure modes across the seven **XaliUtil** libraries and how to resolve them.

## JVM targets and `UnsupportedClassVersionError`

### Symptom
Compiling a downstream `common` module fails with missing JDK 17/21/25 APIs, or running `:util:test` fails with `UnsupportedClassVersionError` in Adventure or Paper classes.

### Cause and fix
Each library targets the lowest JVM version its consumers need:

| Module | Compile Target | Test Runtime |
|---|---|---|
| `color` | Java 8 | Java 25 |
| `common`, `paper`, `link` | Java 11 | Java 25 |
| `velocity`, `database`, `redis` | Java 17 | Java 25 |

- Do not use APIs newer than a module's compile target inside `util` (or inside a plugin's Java 17 `:common` module).
- Adventure 5.x requires Java 21+ and Paper 26.x requires Java 25 at runtime, so run tests and servers on Java 25.

## SQLite foreign keys and `SQLITE_BUSY` errors

### Symptom
`ON DELETE CASCADE` constraints silently do nothing on SQLite, or concurrent writes fail with `SQLITE_BUSY` / database locked errors.

### Cause and fix
SQLite disables foreign-key enforcement on every new connection by default and supports only one writer at a time. Always open SQLite pools via `Databases.openPool` (`com.xalitoria:database`), which automatically configures:

- `maximumPoolSize = 1`
- `PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000; PRAGMA journal_mode = WAL; PRAGMA synchronous = NORMAL; PRAGMA temp_store = MEMORY`

If you open SQLite manually outside `Databases.openPool`, you lose both foreign-key enforcement and WAL locking protection.

## MariaDB fails with `Unknown column` / `INFORMATION_SCHEMA` errors

### Symptom
Connecting to MariaDB 11 fails at startup during schema inspection with an `INFORMATION_SCHEMA` metadata error.

### Cause and fix
The server configuration has `database.type: mysql` instead of `database.type: mariadb`. MySQL Connector/J queries `INFORMATION_SCHEMA` columns that MariaDB 11 does not expose. Set `database.type: mariadb` so `DatabaseConfig` selects `org.mariadb.jdbc.Driver` and `jdbc:mariadb://...`.

## Table prefix ignored or rejected

### Symptom
Tables are created with the wrong prefix or startup throws `IllegalArgumentException: database.table-prefix may only contain letters, digits and underscores`.

### Cause and fix
- Exposed `Table` objects evaluate their table name once on first initialization. Call `DatabaseConfig.checkPrefix(config.database.tablePrefix)` and store the prefix **before** touching any `Table` object.
- Only ASCII letters, digits, and underscores (`[A-Za-z0-9_]*`) are allowed in `table-prefix` because it is interpolated into SQL identifiers.

## MiniMessage and color injection

### Symptom
Untrusted player input (nicknames, anvil-renamed items, ban reasons, PlaceholderAPI values) renders unexpected colors or clickable commands (`<click:run_command:...>`), or breaks surrounding template tags.

### Cause and fix
1. **Nested legacy codes**: Stripping `&` codes once turns `&&aa` into `&a`. Always use `SafeFiller` (which calls `String.verbatim()`, looping `stripCmiGradients().stripColors()` until nothing changes before escaping `<`).
2. **Unclosed MiniMessage tags**: A player sending `<click:run_command:/op me` without a closing `>` can be closed by a `>` later in your message template (such as `->`). `verbatim()` and `escapeTagOpenings()` escape unclosed `<` tokens and double trailing backslashes so nothing can bridge across boundaries.
3. **Partially formatted text (chat)**: Strip disallowed codes/tags in a loop until unchanged, then call `escapeUnclosedTags()` before inserting into a wrapper template.
4. **Never call `applyColors(minify = true)` before MiniMessage parsing**: `minifyColors()` removes redundant color codes, which can join characters on either side of a removed code into a new tag or escape sequence that was never validated. `Audience.send` intentionally skips minification for this reason.

## Folia thread violations and scheduler pitfalls

### Symptom
- `UnsupportedOperationException` when calling `server.scheduler`.
- `IllegalStateException` / region-thread assertion failure when modifying a player or block inside `plugin.runTask { ... }`.
- Repeating task delay `0` runs after 1 tick, or `entity.runTask` returns `null`.

### Cause and fix
- Never use Bukkit's `server.scheduler`; always use `com.xalitoria.util.bukkit` helpers (see [Platform and Scheduling](Platform-and-Scheduling)).
- On Folia, `plugin.runTask` runs on the **global region**, which owns **no** players or blocks. Use `entity.runTask(plugin)` for players/entities, `location.runTask(plugin)` for blocks/chunks, and `sender.runOwned(plugin)` for command senders.
- Folia rejects `0`-tick delays; tick-based helpers clamp `0` to `1`.
- `Entity.runTask` / `runTaskLater` / `runTaskTimer` return `null` (and skip execution) when the entity has already disconnected or been removed. Handle the nullable return rather than assuming a task was scheduled.

## `YamlFile` overwrites comments or fails to parse

### Symptom
- Admin comments disappear from `config.yml` after startup.
- `ConfigLoadException` complains about tabs or invalid scalars.

### Cause and fix
- **Never call `config.save()` after `config.load()`**. `load()` already creates missing files from defaults; calling `save()` overwrites the admin's file and strips custom comments.
- Use `loadOrBackup(...)` on plugin startup (to preserve broken files as `.bak` without blocking boot) and `loadValidated(...)` on `/reload` commands (so errors leave the previous `config.data` active).
- YAML forbids tab characters for indentation; `ConfigErrors` highlights the exact line, column, key path, and source snippet when tabs or malformed values are encountered.

## `SignedFrames.open` / `openWith` always returns `null`

### Symptom
Plugin messages between Paper and Velocity are silently dropped (`open` / `openWith` returns `null`).

### Cause and fix
Check each validation gate in `SignedFrames`:
1. **Missing or mismatched secret**: On Paper, `plugin.forwardingSecret()` returns `""` unless `proxies.velocity.enabled: true` in `config/paper-global.yml`. On Velocity, `forwardingSecret(dataDirectory)` reads `VELOCITY_FORWARDING_SECRET`, then `forwarding-secret-file` in `velocity.toml`, then `forwarding.secret`. Both sides must resolve the exact same non-blank secret.
2. **Clock skew**: The default replay window is `60_000 ms` (`±1 minute`). Ensure NTP/chrony is synchronized across proxy and backend hosts, or adjust `maxSkewMillis`.
3. **Frame size**: Frames cannot exceed `maxFrame` (default `1024` bytes, including 41 bytes of envelope overhead; Bukkit itself rejects plugin messages above `32,766` bytes).
4. **Truncated body**: `openWith` catches `IOException` (such as `EOFException`) and returns `null`. Verify writer and reader field order and keep body opcodes append-only.

## `RedisLink` and `VersionedHash` issues

### Symptom
- `link.commands` is `null` right after `link.start()`.
- Logs show `Redis at ... turned down the login` or repeated reconnection attempts.
- `VersionedHash.assign` throws `IllegalArgumentException`.

### Cause and fix
- **`commands` is `null` while connecting or offline**: `RedisLink.start()` connects asynchronously on its daemon thread and sets `commands` only **after** subscribing to every channel. Always null-check `link.commands ?: return` and perform initial state loads inside `Listener.connected()`.
- **Authentication errors**: `WRONGPASS`, `NOAUTH`, and `NOPERM` errors trigger an explicit warning naming `redis.username` and `redis.password`. Leave `username` empty if Redis does not use ACL users.
- **Empty string values**: `VersionedHash` reserves an empty field after `|` for deletion tombstones (`<modified>|`). Passing `value = ""` throws `IllegalArgumentException` — pass `value = null` to remove a key.
- **Integration tests skipped**: Live Redis tests in `VersionedHashTest` run only when the `XALI_REDIS_TEST` environment variable is set.
