# Config and Data

XaliUtil provides shared utilities for YAML configuration, duration parsing, SQL connection pooling, Redis synchronization, non-blocking offline caches, and time-windowed leaderboards.

## YAML configuration (`YamlFile` and `ConfigErrors`)

`YamlFile<T>` (`com.xalitoria.util.config`, in `util:common`) loads and saves `@Serializable` data classes via **kaml** with `strictMode = false` (unknown keys are ignored across upgrades) and `encodeDefaults = true`.

```kotlin
import com.charleskorn.kaml.YamlComment
import com.xalitoria.util.config.ConfigLoadException
import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.config.YamlFile
import com.xalitoria.util.config.logConfigError
import com.xalitoria.util.kotlin.parseDuration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MainConfig(
    val language: String = "en-us",
    @YamlComment("How long cached entries stay fresh, e.g. 30s, 5m, 1h 30m.")
    @SerialName("cache-ttl")
    val cacheTtl: String = "5m",
    val database: DatabaseConfig = DatabaseConfig(
        tablePrefix = "xaliexample_",
        sqlite = DatabaseConfig.Sqlite("xaliexample.db"),
        mysql = DatabaseConfig.Mysql(database = "xaliexample"),
    ),
)

val configFile = YamlFile(dataPath.resolve("config.yml"), MainConfig.serializer(), ::MainConfig)

// 1. Startup: backs up a broken config to config.yml.bak and writes clean defaults
configFile.loadOrBackup(
    validate = { cfg -> parseDuration("cache-ttl", cfg.cacheTtl) },
    onBackup = { bak, err ->
        logger.warning("Backed up broken config to ${bak.fileName}: ${err.message}")
    },
)

// 2. Reload command: strict load keeps previous configFile.data intact on failure
try {
    configFile.loadValidated(validate = { cfg -> parseDuration("cache-ttl", cfg.cacheTtl) })
} catch (e: ConfigLoadException) {
    logger.logConfigError(e, debug = isDebug, hint = "Fix the error and run /xaliexample reload.")
}
```

### `YamlFile<T>` methods

| Member | Behavior |
|---|---|
| `file: Path` | Backing file path on disk. |
| `@Volatile data: T` | Current immutable configuration snapshot. |
| `load(copyDefaultFromResources = {})` | Writes defaults if missing; parses into `data` or throws `ConfigLoadException` leaving `data` unchanged. |
| `loadValidated(validate, copyDefaultFromResources = {})` | Runs `validate(decoded)` before replacing `data`. |
| `loadOrBackup(copyDefaultFromResources = {}, validate = {}, onBackup = { _, _ -> }): Path?` | Moves broken/incompatible files (`SerializationException`, `IllegalArgumentException`, `MalformedInputException`) to `<name>.bak` (or `.bak.1`, `.bak.2`, ...), writes defaults, calls `onBackup`, and returns the backup `Path` (or `null` when clean). |
| `save(value: T = this.data)` | Atomically serializes `value` via a temp file + `ATOMIC_MOVE` (falling back to `REPLACE_EXISTING`) and updates `data`. |

> [!WARNING]
> Never call `save()` after `load()`. `load()` already writes a missing file with defaults. Once on disk, the file belongs to the server administrator (including comments); only an explicit admin write command or `loadOrBackup` recovery should overwrite it. Give every new config field a sensible default.

### Readable config errors (`ConfigErrors`)

`ConfigErrors` formats kaml, SnakeYAML, serialization, UTF-8, and I/O exceptions into a one-line `summary` and a caret-annotated `details` snippet:

```text
config.yml (line 14, col 9) at 'database.mysql.port': expected a whole number, got 'abc'
  14 |   port: abc
     |         ^
```

Use `Logger.logConfigError(...)` (`java.util.logging.Logger` in `util:common`, `org.slf4j.Logger` in `util:velocity`) to log the report without stack traces unless `debug = true`.

## Durations, ticks, collections, and core serializers

### `com.xalitoria.util.kotlin`

- **`parseDuration(key: String, text: String): kotlin.time.Duration`**: Parses human durations (`30s`, `5m`, `2h`, `1d`, `1h 30m`). Rejects negative or non-finite values with an `IllegalArgumentException` naming `key`.
- **`ticks(interval: () -> Long): Flow<Unit>`**: Emits `Unit` every `interval()` milliseconds (clamped to `>= 1L`), re-reading `interval` on every cycle so reloaded config values take effect immediately.
- **`MutableCollection<T>.toggle(element: T, state: Boolean? = null): Boolean`**: Adds `element` if absent (`true`), removes all copies (`false`), or flips (`null`), returning the new state.
- **`String.matchesQuery(query: String): Boolean`** & **`Collection<T>.stringFilter(query)`**: Case-insensitive tab-completion filter — prefix match for 1-character queries, substring match for 2+ characters.

```kotlin
import com.xalitoria.util.kotlin.parseDuration
import com.xalitoria.util.kotlin.stringFilter

val ttl = parseDuration("cache-ttl", "1h 30m")                           // 1h 30m
val hits = listOf("survival", "skyblock", "lobby").stringFilter("sky")   // ["skyblock"]
```

### `com.xalitoria.util.serial`

- **`BigDecimalSerializer`**, **`XBigDecimal`** (`@Serializable(BigDecimalSerializer::class) BigDecimal`), and **`String.toBigDecimalOrNull()`**.
- **`UuidSerializer`**, **`UniqueId`** (`@Serializable(UuidSerializer::class) UUID`), and **`String.toUuidOrNull()`**.

## SQL databases (`DatabaseConfig` and `util/database`)

`DatabaseConfig` lives in `util:common` (`com.xalitoria.util.config`). Connection pooling, Exposed setup, schema migration, and suspending transactions live in `com.xalitoria:database` (`com.xalitoria.util.database`, Java 17).

```kotlin
import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.database.Databases
import com.xalitoria.util.database.inTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

// 1. Validate and store the table prefix BEFORE any Exposed Table initializes
val prefix = DatabaseConfig.checkPrefix(config.database.tablePrefix)

// 2. Open the HikariCP pool (connects immediately; fails startup if DB is down)
val dataSource = Databases.openPool(
    poolName = "XaliExample-DB",
    dataFolder = plugin.dataFolder,
    settings = config.database,
    minimumRemotePool = 2,
)

// 3. Connect Exposed with deadlock retry
val database = Databases.connect(
    dataSource,
    retry = Databases.Retry(attempts = 8, minDelayMillis = 5, maxDelayMillis = 60),
)

// 4. Create missing tables, columns, and indexes (parents before referencing children)
Databases.migrate(database, AccountTable, BalanceTable) { sql ->
    logger.fine("Schema statement: $sql")
}

// 5. Run suspending transactions on Dispatchers.IO (nested calls join the active transaction)
val count: Long = database.inTransaction {
    BalanceTable.selectAll().count()
}
```

### Database behavior by engine

| Type (`database.type`) | Driver | Pool & Connection Details |
|---|---|---|
| `sqlite` | `org.sqlite.JDBC` | Single connection (`maximumPoolSize = 1`). Runs `PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000; PRAGMA journal_mode = WAL; PRAGMA synchronous = NORMAL; PRAGMA temp_store = MEMORY` on every connection. |
| `mariadb` | `org.mariadb.jdbc.Driver` | `pool-size` connections (at least `minimumRemotePool`), `keepaliveTime = 300_000`, `connectionTimeout = 10_000`, `sslMode=verify-full` or `disable`. |
| `mysql` | `com.mysql.cj.jdbc.Driver` | Same pool settings as MariaDB plus `useSSL`, server-side prepared statement caching (`cachePrepStmts`, `prepStmtCacheSize=250`, `prepStmtCacheSqlLimit=2048`, `useServerPrepStmts`), and `rewriteBatchedStatements=true`. |

> [!WARNING]
> Use `type: mariadb` for MariaDB servers. MySQL Connector/J queries `INFORMATION_SCHEMA` metadata columns that MariaDB 11 does not expose and fails during startup.

> [!NOTE]
> If a plugin adds extra settings to the `database:` section, implement `DatabaseSettings` instead of nesting `DatabaseConfig` so `Databases.openPool` still accepts it directly.

## Redis (`util/redis`)

`com.xalitoria:redis` (`com.xalitoria.util.redis`, Java 17) is a standalone Jedis library with no dependency on `util:common`. Use it when state must sync to servers with zero players online (plugin channels via `util/link` require an online player).

| Type | Responsibility |
|---|---|
| `RedisConfig` | `@Serializable` config section (`enable`, `host`, `port`, `username`, `password`, `ssl`, `prefix`) with log-safe `address` and `login` properties. |
| `RedisLog` | Logging adapter (`info`, `warn`, `debug`) keeping `redis` independent of JUL and SLF4J. |
| `RedisLink` | `AutoCloseable` dual-connection client: one dedicated `Jedis` subscriber thread and one `RedisClient` (`commands`, `null` while disconnected). Reconnects with exponential backoff (`1s`, `2s`, `4s`, ... capped at `30s`), logs outages once at `warn` (retries at `debug`), detects `WRONGPASS`/`NOAUTH` auth errors, and fires `Listener.connected()` only **after** all channels are subscribed. |
| `VersionedHash` | Redis hash + pub/sub channel where the newest write wins atomically via cached Lua scripts (`EVALSHA` with `EVAL` fallback) using Redis's `TIME` clock. Senders pass only `age` (ms ago on their clock), avoiding clock-skew issues. |

```kotlin
import com.xalitoria.util.redis.Assigned
import com.xalitoria.util.redis.RedisLink
import com.xalitoria.util.redis.Versioned
import com.xalitoria.util.redis.VersionedHash

val shared = VersionedHash(
    hash = "${config.redis.prefix}:announcements",
    channel = "${config.redis.prefix}:announcements:changed",
)

val link = RedisLink(
    config = config.redis,
    channels = listOf(shared.channel),
    log = myRedisLog,
    threadName = "xaliexample-redis",
    whenDown = "changes stay local until Redis is back",
    listener = object : RedisLink.Listener {
        override fun connected() = pullAll()                         // all channels subscribed; safe to sync
        override fun message(channel: String, message: String) = pullOne(key = message)
    },
)
link.start()

// Write a versioned entry (pass value = null to delete with a tombstone):
val client = link.commands ?: return                                 // null while connecting or offline
when (val result = shared.assign(client, key = "welcome", age = 0L, value = payload)) {
    is Assigned.Taken -> saveLocalTimestamp(result.modified)         // local write won
    is Assigned.Newer -> applyRemote(result.held)                    // remote server had a newer write
}

// Re-seed Redis after a flush using locally known entries:
shared.restore(client, Versioned(key = "welcome", modified = knownModified, value = payload))
```

> [!NOTE]
> `VersionedHash` stores each field as `<modified>|<value>`. An empty value after `|` marks a deletion tombstone so stale servers cannot restore deleted keys. Because `""` is reserved, passing `value = ""` throws `IllegalArgumentException` — pass `value = null` to delete a key.

## Non-blocking offline cache (`OfflineCache`)

`OfflineCache<K, T>` (`com.xalitoria.util.cache`, in `util:common`) keeps database values in memory for synchronous callers (such as PlaceholderAPI expansions on a Folia region thread) that must not block on I/O.

- The first `get(key)` starts an async `load(key)` coroutine and returns `null`.
- Later `get(key)` calls return an immutable `OfflineCache.Read<T>(value, at)` immediately (`value == null` caches a missing row). When `now - read.at > maxAge()`, `get` returns the stale value and starts one background refresh.
- Local updates via `put(key, value)`, `invalidate(key)`, `invalidateAll()`, `forget(key)`, or `clear()` increment slot versions/epochs so in-flight loads never overwrite newer data.
- Call `sweep(keep = { it in onlineUuids })` periodically to evict entries idle for `OfflineCache.IDLE_MINUTES` (`10` minutes). Size is capped at `maxEntries` (default `10_000`).

```kotlin
import com.xalitoria.util.cache.OfflineCache
import java.util.UUID

val cache = OfflineCache<UUID, Long>(
    scope = pluginScope,
    maxAge = { 60_000L },
    failed = { uuid, err -> logger.warning("Failed to load $uuid: ${err.message}") },
    load = { uuid -> database.inTransaction { fetchPlaytime(uuid) } },
)

// Safe to call synchronously on a region thread:
val seconds = cache.get(player.uniqueId)?.value ?: 0L // 0L on first miss, cached value thereafter

// Immediate local update:
cache.put(player.uniqueId, newSeconds)
```

## Leaderboard periods (`Period`, `PeriodClock`, `Window`, `Snapshot`)

`com.xalitoria.util.time` (`util:common`) computes `[from, until)` epoch-millisecond windows for timestamped leaderboard rows so rankings never rely on counter resets:

- **Calendar**: `DAY` (`day`), `WEEK` (`week`), `MONTH` (`month`), `YEAR` (`year`) — DST-aware calendar boundaries in the configured `ZoneId` and `DayOfWeek`.
- **Rolling**: `ROLLING_DAY` (`rolling_day`, 24h), `ROLLING_WEEK` (`rolling_week`, 7d), `ROLLING_MONTH` (`rolling_month`, 30d), `ROLLING_YEAR` (`rolling_year`, 365d).
- **All-time**: `ALL` (`all`).

```kotlin
import com.xalitoria.util.time.Period
import com.xalitoria.util.time.PeriodClock
import com.xalitoria.util.time.Snapshot

// Empty timeZone uses ZoneId.systemDefault(); invalid values throw IllegalArgumentException naming key
val clock = PeriodClock.of(config.timeZone, config.weekStartsOn, key = "leaderboard")
val window = clock.window(Period.WEEK) // [from, until) in epoch ms (e.g. Mon 00:00 -> next Mon 00:00)

// Query rows in window:
// Table.selectAll().where { (Table.at greaterEq window.from) and (Table.at less window.until) }

// Parse placeholder suffixes:
val split = Period.split("rolling_week_3_name") // Period.Split(ROLLING_WEEK, "3_name")

// Guard an in-memory cached board across calendar midnight rollovers:
val snapshot = Snapshot(window, entries)
val currentEntries = snapshot.at() // empty once window.isOver(now), until refreshed at clock.nextBoundary()
```

## See also

- [Platform and Scheduling](Platform-and-Scheduling#paper-and-folia-scheduling-comxalitoriautilbukkit) — returning from database work to Paper/Folia entity or region threads.
- [Troubleshooting](Troubleshooting) — Problem/Fix entries for SQLite, MariaDB, `YamlFile`, and Redis.
