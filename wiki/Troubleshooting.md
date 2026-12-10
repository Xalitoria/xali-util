# Troubleshooting

Common issues across the seven **XaliUtil** libraries and how to fix them.

## JVM targets and `UnsupportedClassVersionError`

**Problem**: Compiling a shared `common` module fails on newer JDK APIs, or `./gradlew test` throws `UnsupportedClassVersionError` in Adventure or Paper classes.

**Fix**: Match each module's compile target and run tests/servers on Java 25 (required by Adventure 5.x and Paper 26.x at runtime):

| Module | Compile Target | Test Runtime |
|---|---|---|
| `color` | Java 8 | Java 25 |
| `common`, `paper`, `link` | Java 11 | Java 25 |
| `velocity`, `database`, `redis` | Java 17 | Java 25 |

## SQLite foreign keys and `SQLITE_BUSY` errors

**Problem**: `ON DELETE CASCADE` does nothing on SQLite, or concurrent writes fail with `SQLITE_BUSY` / database locked errors.

**Fix**: SQLite disables foreign keys per connection by default and allows one writer at a time. Always open SQLite pools through `Databases.openPool` (`com.xalitoria:database`), which applies `maximumPoolSize = 1` and:

```sql
PRAGMA foreign_keys = ON;
PRAGMA busy_timeout = 5000;
PRAGMA journal_mode = WAL;
PRAGMA synchronous = NORMAL;
PRAGMA temp_store = MEMORY;
```

## MariaDB fails with `Unknown column` or `INFORMATION_SCHEMA` errors

**Problem**: Startup schema inspection fails against MariaDB 11 with an `INFORMATION_SCHEMA` metadata error.

**Fix**: MySQL Connector/J queries metadata columns removed in MariaDB 11. Set `database.type: mariadb` so `DatabaseConfig` selects `org.mariadb.jdbc.Driver` and `jdbc:mariadb://...`.

**File** `config.yml`

```yaml
# Bad: loads MySQL Connector/J against MariaDB 11
database:
  type: mysql
  mysql:
    host: 127.0.0.1
    port: 3306
    database: myplugin

# Good: loads org.mariadb.jdbc.Driver
database:
  type: mariadb
  mysql:
    host: 127.0.0.1
    port: 3306
    database: myplugin
```

## Table prefix ignored or rejected

**Problem**: Tables use the wrong prefix, or startup throws `IllegalArgumentException: database.table-prefix may only contain letters, digits and underscores`.

**Fix**: Exposed `Table` objects compute their table name once on first initialization, and only `[A-Za-z0-9_]*` is permitted. Validate and store the prefix before touching any `Table`:

```kotlin
// Bad: BalanceTable initializes before the prefix is set
Databases.migrate(db, BalanceTable)
tablePrefix = DatabaseConfig.checkPrefix(config.database.tablePrefix)

// Good: validate and store first, then initialize Table objects
tablePrefix = DatabaseConfig.checkPrefix(config.database.tablePrefix)
Databases.migrate(db, AccountTable, BalanceTable)
```

## MiniMessage injection and the `applyColors(true)` bug

**Problem**: Untrusted player text (nicknames, anvil-renamed items, ban reasons, PlaceholderAPI values) injects colors or `<click:run_command:...>` actions, or breaks outer tags.

**Fix**:
1. Strip nested legacy codes (`&&aa` → `&a`) and unclosed `<` tokens through `SafeFiller` (which calls `String.verbatim()`).
2. Never call `applyColors(minify = true)` before MiniMessage parsing: `minifyColors()` strips redundant codes and can fuse surrounding text into a new, unvalidated MiniMessage tag. (`Audience.send` skips minification for this reason.)
3. For partially formatted text (such as player chat), strip disallowed codes/tags in a loop until unchanged, then call `escapeUnclosedTags()`.

```kotlin
// Bad: raw interpolation, single-pass strip, and applyColors(true) before MiniMessage
val broken = "&7${player.name} renamed to ${itemName.stripColors()}".applyColors(minify = true)
player.send(broken)

// Good: fill templates with SafeFiller and send directly
val safe = filler.fill(
    "&7{player} renamed to &f{item}",
    "player" to player.name,
    "item" to itemName,
)
player.send(safe)
```

## Folia thread violations and scheduler pitfalls

**Problem**:
- `UnsupportedOperationException` when calling `server.scheduler`.
- `IllegalStateException` / region-thread violation when touching a player or block inside `plugin.runTask { ... }`.
- Delay `0` runs after 1 tick, or `entity.runTask` returns `null`.

**Fix**: Use the owning scheduler in `com.xalitoria.util.bukkit` (see [Platform and Scheduling](Platform-and-Scheduling#paper-and-folia-scheduling-comxalitoriautilbukkit)). On Folia, `plugin.runTask` runs on the global region, which owns no players or blocks.

```kotlin
// Bad: crashes on Folia (Bukkit scheduler is absent; global region owns no players or blocks)
plugin.server.scheduler.runTask(plugin, Runnable { player.heal(4.0) })
plugin.runTask { location.block.type = Material.AIR }

// Good: schedule on the thread that owns the entity, location, or sender
player.runTask(plugin) { player.heal(4.0) }
location.runTask(plugin) { location.block.type = Material.AIR }
sender.runOwned(plugin) { sender.sendMessage(report) }
```

- Tick-based helpers clamp `0`-tick delays to `1` because Folia rejects `0`.
- `Entity.runTask` / `runTaskLater` / `runTaskTimer` return `null` when the entity is already retired or offline. Handle the nullable return.

## `YamlFile` overwrites comments or fails to parse

**Problem**: Admin comments vanish from `config.yml` on restart, or `ConfigLoadException` reports tabs or invalid scalars.

**Fix**: Never call `save()` after `load()`. `load()` already creates missing files from defaults; calling `save()` overwrites the admin's file and strips comments. YAML also forbids tab indentation — `ConfigErrors` / `logger.logConfigError(...)` reports the exact line, column, key path, and source snippet.

```kotlin
// Bad: overwrites config.yml on every start and strips admin comments
configFile.load()
configFile.save()

// Good: loadOrBackup on startup; loadValidated on /reload
configFile.loadOrBackup(
    validate = { cfg -> parseDuration("cache-ttl", cfg.cacheTtl) },
    onBackup = { bak, err -> logger.warning("Backed up broken config to ${bak.fileName}: ${err.message}") },
)
```

## `SignedFrames.open` or `openWith` always returns `null`

**Problem**: Paper ↔ Velocity plugin messages are silently dropped (`open` / `openWith` returns `null`), or `seal` throws `IllegalArgumentException: There is no secret to sign with`.

**Fix**: Read Velocity's forwarding secret on both sides and verify it is non-blank:

```kotlin
// Bad: hardcoded/mismatched secret or unguarded blank secret
val frames = SignedFrames()
val packet = frames.seal("guessed-secret", payload) // rejected by the other side

// Good: read Velocity's forwarding secret and guard against missing values
// Paper:
val secret: String = plugin.forwardingSecret()
if (secret.isBlank()) {
    logger.warning("Velocity forwarding is disabled in config/paper-global.yml; proxy sync off.")
    return
}
// Velocity:
val proxySecret: String? = forwardingSecret(dataDirectory)
if (proxySecret == null) {
    logger.warn("Velocity forwarding secret not found; proxy sync off.")
    return
}
```

If frames still fail, check all four `SignedFrames` gates:
1. **Secret**: Paper requires `proxies.velocity.enabled: true` in `config/paper-global.yml`. Velocity checks `VELOCITY_FORWARDING_SECRET`, `forwarding-secret-file` in `velocity.toml`, then `forwarding.secret`.
2. **Clock skew**: Default replay window is `60_000 ms` (`±1 minute`). Keep NTP/chrony synced across hosts or raise `maxSkewMillis`.
3. **Frame size**: Frames cannot exceed `maxFrame` (default `1024` bytes including 41-byte overhead; Bukkit caps plugin messages at `32,766` bytes).
4. **Truncated body**: `openWith` returns `null` on `IOException` (such as `EOFException`). Match writer/reader field order and keep opcodes append-only.

## `RedisLink` and `VersionedHash` issues

**Problem**:
- `link.commands` is `null` right after `link.start()`.
- Logs report `Redis at ... turned down the login` or repeated reconnects.
- `VersionedHash.assign` throws `IllegalArgumentException`.

**Fix**: `RedisLink.start()` connects asynchronously and exposes `commands` only after subscribing to all channels. `VersionedHash` reserves `""` for deletion tombstones (`<modified>|`), so pass `null` to delete a key.

```kotlin
// Bad: assumes immediate connection and passes "" to delete a key
link.start()
shared.assign(link.commands!!, key = "motd", age = 0L, value = "") // NPE or IllegalArgumentException

// Good: load initial state in Listener.connected(), null-check commands, pass null to delete
val client = link.commands ?: return
shared.assign(client, key = "motd", age = 0L, value = null) // writes deletion tombstone
```

- **Auth errors**: `WRONGPASS`, `NOAUTH`, and `NOPERM` log a warning naming `redis.username` and `redis.password`. Leave `username` blank if Redis does not use ACL users.
- **Skipped tests**: Live Redis tests in `VersionedHashTest` run only when `XALI_REDIS_TEST` is set.
