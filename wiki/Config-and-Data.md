# Config and Data

XaliUtil standardizes configuration loading, duration parsing, SQL database pooling, Redis state sync, non-blocking offline caching, and time-windowed leaderboards across all Xali plugins.

## YAML configuration (`YamlFile<T>` and `ConfigErrors`)

`YamlFile<T>` (`com.xalitoria.util.config`, in `util:common`) reads and writes `@Serializable` configuration classes via **kaml** with `strictMode = false` (unknown keys are ignored so existing admin configs continue working across upgrades) and `encodeDefaults = true`.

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

// Startup load: backs up a malformed/incompatible file to config.yml.bak (never overwriting older backups)
configFile.loadOrBackup(
    validate = { cfg -> parseDuration("cache-ttl", cfg.cacheTtl) },
    onBackup = { bak, err ->
        logger.warning("Backed up broken config to ${bak.fileName}: ${err.message}")
    },
)

// Reload command: strict load keeps previous configFile.data intact on failure
try {
    configFile.loadValidated(validate = { cfg -> parseDuration("cache-ttl", cfg.cacheTtl) })
} catch (e: ConfigLoadException) {
    logger.logConfigError(e, debug = isDebug, hint = "Fix the error and run /xaliexample reload.")
}
```

### `YamlFile<T>` methods

| Member | Behavior |
|---|---|
| `file: Path` | Backing file path. |
| `@Volatile data: T` | Current immutable configuration snapshot. |
| `load(copyDefaultFromResources = {})` | Writes defaults if the file is missing; parses into `data` or throws `ConfigLoadException` leaving `data` unchanged. |
| `loadValidated(validate, copyDefaultFromResources = {})` | Same as `load`, running `validate(decoded)` before swapping `data`. |
| `loadOrBackup(copyDefaultFromResources = {}, validate = {}, onBackup = { _, _ -> }): Path?` | On a broken/incompatible config (`SerializationException`, `IllegalArgumentException`, `MalformedInputException`), moves the file to `<name>.bak` (or `.bak.1`, `.bak.2`, ...), writes fresh defaults, invokes `onBackup`, and returns the backup `Path` (or `null` when clean). |
| `save(value: T = this.data)` | Atomically serializes `value` via a temp file + `ATOMIC_MOVE` (falling back to `REPLACE_EXISTING`) and updates `data`. |

> [!WARNING]
> **Never call `save()` after `load()`.** `load()` already writes a missing file with defaults. Once a file exists on disk, it belongs to the server administrator (including custom comments and formatting) — only an explicit admin write command or `loadOrBackup` recovery should rewrite it. Always give newly added settings sensible defaults.

### Formatting config errors (`ConfigErrors`)

`ConfigErrors` converts kaml, SnakeYAML, serialization, UTF-8, and I/O errors into single-line summaries (`summary`) and caret-annotated source snippets (`details`):

```text
config.yml (line 14, col 9) at 'database.mysql.port': expected a whole number, got 'abc'
  14 |   port: abc
     |         ^
```

Use `Logger.logConfigError(...)` (available for `java.util.logging.Logger` in `util:common` and `org.slf4j.Logger` in `util:velocity`) to log the formatted report while omitting stack traces unless `debug = true`.

## Durations, ticks, collections, and core serializers

### `com.xalitoria.util.kotlin` (`util:common`)

- **`parseDuration(key: String, text: String): kotlin.time.Duration`**: Parses human durations such as `30s`, `5m`, `2h`, `1d`, or `1h 30m`. Rejects non-finite and negative durations with an `IllegalArgumentException` naming `key`.
- **`ticks(interval: () -> Long): Flow<Unit>`**: Emits `Unit` every `interval()` milliseconds (clamped to `>= 1L`), re-reading `interval` on every cycle so reloaded config intervals take effect immediately.
- **`MutableCollection<T>.toggle(element: T, state: Boolean? = null): Boolean`**: Adds `element` if absent (`true`), removes all copies (`false`), or flips (`null`), returning the resulting state.
- **`String.matchesQuery(query: String): Boolean`** & **`Collection<T>.stringFilter(query)`**: Case-insensitive tab-completion filter — prefix match for 1-character queries, substring match for longer queries.

### `com.xalitoria.util.serial` (`util:common`)

- **`BigDecimalSerializer`**, **`XBigDecimal`** (`@Serializable(BigDecimalSerializer::class) BigDecimal`), and **`String.toBigDecimalOrNull()`**.
- **`UuidSerializer`**, **`UniqueId`** (`@Serializable(UuidSerializer::class) UUID`), and **`String.toUuidOrNull()`**.

## Databases (`DatabaseConfig` + `util/database`)

`DatabaseConfig` lives in `util:common` (`com.xalitoria.util.config`), while connection pooling, Exposed wiring, migrations, and suspending transactions live in `com.xalitoria:database` (`com.xalitoria.util.database`, Java 17).

```kotlin
import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.database.Databases
import com.xalitoria.util.database.inTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

// 1. Validate and store the table prefix BEFORE any Exposed Table object initializes!
val prefix = DatabaseConfig.checkPrefix(config.database.tablePrefix)

// 2. Open the HikariCP pool (connects immediately; fails plugin enable if DB is down)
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

// 5. Run suspending transactions on Dispatchers.IO
val count = database.inTransaction {
    BalanceTable.selectAll().count()
}
```

### Database behavior by engine

| Type (`database.type`) | Driver | Pool & Connection Details |
|---|---|---|
| `sqlite` | `org.sqlite.JDBC` | Single connection (`maximumPoolSize = 1`, SQLite has one writer). Automatically executes `PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000; PRAGMA journal_mode = WAL; PRAGMA synchronous = NORMAL; PRAGMA temp_store = MEMORY` on every connection. |
| `mariadb` | `org.mariadb.jdbc.Driver` | `pool-size` connections (at least `minimumRemotePool`), `keepaliveTime = 300_000`, `connectionTimeout = 10_000`, `sslMode=verify-full` or `disable`. |
| `mysql` | `com.mysql.cj.jdbc.Driver` | Same pool settings as MariaDB plus `useSSL`, server-side prepared statement caching (`cachePrepStmts`, `prepStmtCacheSize=250`, `prepStmtCacheSqlLimit=2048`, `useServerPrepStmts`), and `rewriteBatchedStatements=true`. |

> [!WARNING]
> Always use `type: mariadb` for MariaDB servers. MySQL Connector/J queries `INFORMATION_SCHEMA` metadata columns that MariaDB 11 does not expose and fails during startup.

> [!NOTE]
> If your plugin needs extra settings inside the `database:` block, implement `DatabaseSettings` instead of nesting `DatabaseConfig` so `Databases.openPool` still works directly.

## Redis (`util/redis`)

`com.xalitoria:redis` (`com.xalitoria.util.redis`, Java 17) is a standalone Jedis library with no dependency on `util:common`, making it easy to use on Velocity proxies as well as Paper servers. Use it when state must sync even to servers with zero players online (unlike plugin channels via `util/link`, which require an online player).

| Type | Responsibility |
|---|---|
| `RedisConfig` | `@Serializable` config section (`enable`, `host`, `port`, `username`, `password`, `ssl`, `prefix`), plus log-safe `address` and `login` properties. |
| `RedisLog` | Logging adapter interface (`info`, `warn`, `debug`) keeping `util/redis` independent of JUL/SLF4J. |
| `RedisLink` | `AutoCloseable` managed dual-connection client: one dedicated `Jedis` subscriber thread and one `RedisClient` (`commands`, `null` while disconnected). Reconnects with exponential backoff (`1s`, `2s`, `4s`, ... capped at `30s`), logs outages once at `warn` (and retries at `debug`), detects `WRONGPASS`/`NOAUTH` auth errors, and fires `Listener.connected()` only **after** all channels are subscribed. |
| `VersionedHash` | Redis hash + pub/sub change channel where the newest write wins atomically via cached Lua scripts (`EVALSHA` with `EVAL` fallback) using Redis's own `TIME` clock. Senders pass only `age` (ms ago on their own clock), preventing clock-skew bugs across servers. |

```kotlin
import com.xalitoria.util.redis.Assigned
import com.xalitoria.util.redis.RedisConfig
import com.xalitoria.util.redis.RedisLink
import com.xalitoria.util.redis.RedisLog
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
        override fun connected() = pullAll()
        override fun message(channel: String, message: String) = pullOne(key = message)
    },
)
link.start()

// Writing a versioned value (null deletes the key using an empty tombstone):
val client = link.commands ?: return
when (val result = shared.assign(client, key = "welcome", age = 0L, value = payload)) {
    is Assigned.Taken -> saveLocalTimestamp(result.modified)
    is Assigned.Newer -> applyRemote(result.held)
}

// Re-seeding Redis after a flush using locally known Versioned entries:
shared.restore(client, Versioned(key = "welcome", modified = knownModified, value = payload))
```

> [!NOTE]
> `VersionedHash` stores each field as `<modified>|<value>`, with nothing after `|` representing a removal tombstone (so stale servers cannot resurrect a deleted key). Because `""` is reserved for tombstones, `value` cannot be an empty string — pass `null` to delete a key.

## Non-blocking offline cache (`OfflineCache<K, T>`)

`OfflineCache<K, T>` (`com.xalitoria.util.cache`, in `util:common`) keeps database-backed values in memory for hot synchronous callers (such as PlaceholderAPI expansions on a Folia region thread) that must never block on I/O.

- The first `get(key)` starts an async `load(key)` coroutine and returns `null`.
- Subsequent `get(key)` calls return an immutable `OfflineCache.Read<T>(value, at)` immediately (`value == null` represents a cached "no row"). Once `now - read.at > maxAge()`, `get` returns the stale value while triggering a single background refresh.
- Local writes via `put(key, value)`, `invalidate(key)`, `invalidateAll()`, `forget(key)`, or `clear()` increment slot versions/epochs so in-flight background reads cannot overwrite newer state.
- Call `sweep(keep = { it in onlineUuids })` on a periodic timer to evict entries idle for `OfflineCache.IDLE_MINUTES` (`10` minutes). The cache also enforces `maxEntries` (default `10_000`).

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
val seconds = cache.get(player.uniqueId)?.value ?: 0L

// Immediate local update:
cache.put(player.uniqueId, newSeconds)
```

## Leaderboard periods (`Period`, `PeriodClock`, `Window`, `Snapshot`)

`com.xalitoria.util.time` (`util:common`) computes consistent time windows for event-timestamped leaderboards so boards never rely on destructive counter resets:

- **Calendar `Period`s**: `DAY` (`day`), `WEEK` (`week`), `MONTH` (`month`), `YEAR` (`year`) — DST-aware calendar boundaries in the configured `ZoneId` and `DayOfWeek`.
- **Rolling `Period`s**: `ROLLING_DAY` (`rolling_day`, 24h), `ROLLING_WEEK` (`rolling_week`, 7d), `ROLLING_MONTH` (`rolling_month`, 30d), `ROLLING_YEAR` (`rolling_year`, 365d).
- **All-time**: `ALL` (`all`).

```kotlin
import com.xalitoria.util.time.Period
import com.xalitoria.util.time.PeriodClock
import com.xalitoria.util.time.Snapshot

// Empty timeZone uses ZoneId.systemDefault(); invalid values throw IllegalArgumentException naming the key
val clock = PeriodClock.of(config.timeZone, config.weekStartsOn, key = "leaderboard")
val window = clock.window(Period.WEEK) // [from, until) in epoch milliseconds

// Query timestamped rows within the window:
// Table.selectAll().where { (Table.at greaterEq window.from) and (Table.at less window.until) }

// Parse placeholder suffixes like "rolling_week_3_name":
val split = Period.split("rolling_week_3_name") // Period.Split(ROLLING_WEEK, "3_name")

// Guard an in-memory cached board across calendar midnight rollovers:
val snapshot = Snapshot(window, entries)
val currentEntries = snapshot.at() // empty once window.isOver(now), until refreshed at clock.nextBoundary()
```

## See also

- [Platform and Scheduling](Platform-and-Scheduling) — running database callbacks safely back on Paper/Folia entity or region threads.
- [Troubleshooting](Troubleshooting) — SQLite foreign keys, MariaDB driver issues, `YamlFile` backups, and Redis outages.
