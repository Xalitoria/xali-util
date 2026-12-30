# Config and Data

XaliUtil gives you ready-made tools for saving and loading data. You can read YAML config files, parse time durations, connect to SQL databases or Redis, cache offline data without lagging the server, and build time-based leaderboards.

## YAML Configuration (`YamlFile` and `ConfigErrors`)

`YamlFile<T>` (`com.xalitoria.util.config`, in `util:common`) loads and saves Kotlin `@Serializable` data classes as YAML files using **kaml**. It ignores unknown keys (`strictMode = false`) so updating your plugin will not crash old configs, and it writes default values (`encodeDefaults = true`) when creating a fresh file.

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
        remote = DatabaseConfig.Remote(database = "xaliexample"),
    ),
)

val configFile = YamlFile(dataPath.resolve("config.yml"), MainConfig.serializer(), ::MainConfig)

// 1. Startup: moves a broken config to config.yml.bak and writes clean defaults
configFile.loadOrBackup(
    validate = { cfg -> parseDuration("cache-ttl", cfg.cacheTtl) },
    onBackup = { bak, err ->
        logger.warning("Backed up broken config to ${bak.fileName}: ${err.message}")
    },
)

// 2. Reload command: strict load keeps the old configFile.data if anything fails
try {
    configFile.loadValidated(validate = { cfg -> parseDuration("cache-ttl", cfg.cacheTtl) })
} catch (e: ConfigLoadException) {
    logger.logConfigError(e, debug = isDebug, hint = "Fix the error and run /xaliexample reload.")
}
```

### `YamlFile<T>` Methods

| Member | What It Does |
|---|---|
| `file: Path` | Path to the YAML file on disk. |
| `@Volatile data: T` | Current immutable config snapshot. |
| `load(copyDefaultFromResources = {})` | Writes defaults if the file is missing. Parses the file into `data`, or throws `ConfigLoadException` without changing `data`. |
| `loadValidated(validate, copyDefaultFromResources = {})` | Runs your `validate(decoded)` check before replacing `data`. |
| `loadOrBackup(copyDefaultFromResources = {}, validate = {}, onBackup = { _, _ -> }): Path?` | Moves broken files (`SerializationException`, `IllegalArgumentException`, `MalformedInputException`) to `<name>.bak` (or `.bak.1`, `.bak.2`, ...), writes fresh defaults, calls `onBackup`, and returns the backup `Path` (or `null` if clean). |
| `save(value: T = this.data)` | Writes `value` safely to a temp file and swaps it into place (`ATOMIC_MOVE`, falling back to `REPLACE_EXISTING`), then updates `data`. |

> [!WARNING]
> Never call `save()` right after `load()`. `load()` already creates a missing file with defaults. After that, the file belongs to the server admin, including any comments they wrote. Only overwrite it on an explicit admin save command or during `loadOrBackup` recovery. Give every new config field a safe default.

### Readable Config Errors (`ConfigErrors`)

`ConfigErrors` turns kaml, SnakeYAML, serialization, UTF-8, and I/O errors into a short `summary` line and a `details` snippet pointing straight at the mistake:

```text
config.yml (line 14, col 9) at 'database.remote.port': expected a whole number, got 'abc'
  14 |   port: abc
     |         ^
```

Call `Logger.logConfigError(...)` (`java.util.logging.Logger` in `com.xalitoria.util.config`, or `org.slf4j.Logger` in `com.xalitoria.util.velocity.config`) to log this cleanly without giant stack traces unless `debug = true`.

## Durations, Ticks, Collections, and Core Serializers

### `com.xalitoria.util.kotlin`

- **`parseDuration(key: String, text: String): kotlin.time.Duration`**: Parses readable times like `30s`, `5m`, `2h`, `1d`, or `1h 30m`. Rejects negative or infinite values with an `IllegalArgumentException` naming `key`.
- **`ticks(interval: () -> Long): Flow<Unit>`**: Sends a tick every `interval()` milliseconds (at least `1L`). It reads `interval()` again on every loop, so reloading a config changes the pace right away.
- **`MutableCollection<T>.toggle(element: T, state: Boolean? = null): Boolean`**: Adds `element` (`true`), removes all copies (`false`), or flips it (`null`), and returns the new state.
- **`String.matchesQuery(query: String): Boolean`**, **`Collection<String>.stringFilter(query)`**, and **`Collection<T>.stringFilter(query, task: (T) -> String?)`**: Case-insensitive tab-completion filter. Uses prefix matching for 1-letter queries and substring matching for 2 or more letters.

```kotlin
import com.xalitoria.util.kotlin.parseDuration
import com.xalitoria.util.kotlin.stringFilter
import com.xalitoria.util.kotlin.ticks
import kotlinx.coroutines.launch

val ttl = parseDuration("cache-ttl", "1h 30m")                           // 1h 30m
val hits = listOf("survival", "skyblock", "lobby").stringFilter("sky")   // ["skyblock"]

// Re-reads config.data.syncIntervalMs on every loop after /reload:
pluginScope.launch {
    ticks { configFile.data.syncIntervalMs }.collect {
        syncSnapshot()
    }
}
```

### `com.xalitoria.util.serial`

- **`BigDecimalSerializer`**, **`XBigDecimal`** (`@Serializable(BigDecimalSerializer::class) BigDecimal`), and **`String.toBigDecimalOrNull()`**.
- **`UuidSerializer`**, **`UniqueId`** (`@Serializable(UuidSerializer::class) UUID`), and **`String.toUuidOrNull()`**.

## SQL Databases (`DatabaseConfig` and `util:database`)

Databases store player data (like balances or homes) so it survives server restarts. Instead of opening a slow new network connection on every query, **HikariCP** keeps a reusable **connection pool** open, and **Exposed** lets you write SQL queries in type-safe Kotlin.

`DatabaseConfig` lives in `util:common` (`com.xalitoria.util.config`). The pool helper, Exposed setup, schema migrations, and async transactions live in `com.xalitoria.util:database` (`com.xalitoria.util.database`, Java 17).

> [!IMPORTANT]
> `DatabaseConfig.checkPrefix(...)` only **validates and returns** your prefix string — it does **not** save it anywhere for you. Store the returned prefix in your own table object (such as `Tables.prefix`) **before** touching any Exposed `Table` object for the first time, because Exposed locks in each table's SQL name the moment that object loads.

```kotlin
import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.database.Databases
import com.xalitoria.util.database.inTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

// 1. Validate the prefix AND store it yourself BEFORE any Exposed Table object initializes.
//    (checkPrefix only checks the string and returns it; it does not save it anywhere.)
Tables.prefix = DatabaseConfig.checkPrefix(config.database.tablePrefix)

// 2. Open the HikariCP connection pool (connects right away; stops startup if DB is down)
val dataSource = Databases.openPool(
    poolName = "XaliExample-DB",
    dataFolder = plugin.dataFolder,
    settings = config.database,
    minimumRemotePool = 2,
)

// 3. Connect Exposed with deadlock retry (deadlock = two writes stuck waiting on each other)
val database = Databases.connect(
    dataSource,
    retry = Databases.Retry(attempts = 8, minDelayMillis = 5, maxDelayMillis = 60),
)

// 4. Create missing tables, columns, and indexes (parent tables before child tables)
Databases.migrate(database, AccountTable, BalanceTable) { sql ->
    logger.fine("Schema statement: $sql")
}

// 5. Run suspending transactions on Dispatchers.IO (nested calls join the active transaction)
val count: Long = database.inTransaction {
    BalanceTable.selectAll().count()
}
```

### Database Behavior by Engine

| Type (`database.type`) | Driver | Pool and Connection Details |
|---|---|---|
| `sqlite` | `org.sqlite.JDBC` | Single connection (`maximumPoolSize = 1`). Runs `PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000; PRAGMA journal_mode = WAL; PRAGMA synchronous = NORMAL; PRAGMA temp_store = MEMORY` on every connection. |
| `mariadb` | `org.mariadb.jdbc.Driver` | `pool-size` connections (at least `minimumRemotePool`), `keepaliveTime = 300_000`, `connectionTimeout = 10_000`, and `sslMode=verify-full` (when `use-ssl: true`) or `sslMode=disable`. |
| `mysql` | `com.mysql.cj.jdbc.Driver` | Same pool settings as MariaDB plus `sslMode=VERIFY_IDENTITY` (when `use-ssl: true`) or `sslMode=DISABLED`, prepared statement caching (`cachePrepStmts`, `prepStmtCacheSize=250`, `prepStmtCacheSqlLimit=2048`, `useServerPrepStmts`), and `rewriteBatchedStatements=true`. |
| `postgresql` (`postgres`) | `org.postgresql.Driver` | Same pool settings as MariaDB plus `sslmode=verify-full` (when `use-ssl: true`) or `sslmode=disable` and `reWriteBatchedInserts=true`. Default PostgreSQL port is `5432` and typical username is `postgres`. |

### Built-In Database Safety Checks

`DatabaseConfig` and `Databases.openPool` validate your config before opening any connection:

- **JDBC injection protection**: `remote.host` and `remote.database` reject blank text, whitespace, control characters, and JDBC URL metacharacters (`/`, `?`, `&`, `#`, `@`, `\`, `(`, `)`, `,`, `=`, `;`, `'`, `"`, plus `:`, `[`, `]` in database names). `remote.port` must be `1..65535`.
- **SQLite path confinement**: `sqlite.filename` cannot be blank, cannot contain `?`, and must stay inside `dataFolder`. Paths using `..` or absolute paths outside the plugin folder are rejected.
- **Table prefix check**: `DatabaseConfig.checkPrefix(...)` checks that your prefix only contains letters, digits, and underscores (`[A-Za-z0-9_]*`), then returns it so you can save it on your tables.

> [!WARNING]
> Always set `type: mariadb` for MariaDB servers. MySQL Connector/J asks for `INFORMATION_SCHEMA` metadata columns that MariaDB 11 removed, which breaks startup.

### Extending `DatabaseSettings`

If your plugin needs extra keys inside the `database:` block (such as a `server-name` or retention setting), implement `DatabaseSettings` instead of nesting `DatabaseConfig`. `Databases.openPool` accepts any `DatabaseSettings` directly:

```kotlin
import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.config.DatabaseSettings
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CustomDatabaseConfig(
    override val type: String = "sqlite",
    @SerialName("table-prefix")
    override val tablePrefix: String = "xaliexample_",
    override val sqlite: DatabaseConfig.Sqlite = DatabaseConfig.Sqlite("xaliexample.db"),
    override val remote: DatabaseConfig.Remote = DatabaseConfig.Remote(database = "xaliexample"),
    @SerialName("purge-days")
    val purgeDays: Int = 30,
) : DatabaseSettings
```

## Redis (`util:redis`)

`com.xalitoria.util:redis` (`com.xalitoria.util.redis`, Java 17) is a standalone **Jedis** wrapper with no dependency on `util:common`. Redis is a fast in-memory message bus and key-value store. Use it when servers need to stay in sync even while nobody is online. (Minecraft plugin messaging via `util:link` needs at least one online player to carry packets.)

| Type | What It Does |
|---|---|
| `RedisConfig` | `@Serializable` config block (`enable`, `host`, `port`, `username`, `password`, `ssl`, `prefix`) with password-safe `address` and `login` properties for logs. |
| `RedisLog` | Tiny logging adapter (`info`, `warn`, `debug`) so `util:redis` does not depend on JUL or SLF4J. |
| `RedisLink` | `AutoCloseable` two-connection pub/sub client with automatic reconnect. |
| `VersionedHash` | Redis hash + pub/sub channel where the newest write always wins. |

How `RedisLink` works:
- Uses one dedicated subscriber thread and one command client (`commands`, which is `null` while offline).
- Requires **at least one** channel in `channels` (passing an empty list throws `IllegalArgumentException`).
- Reconnects with increasing delays (`1s`, `2s`, `4s`, ... up to `30s`), logs outages once at `warn` (retries at `debug`), and spots `WRONGPASS`/`NOAUTH` login errors.
- Calls `Listener.connected()` only **after** every channel is subscribed.

How `VersionedHash` works:
- Runs small server-side Lua scripts inside Redis (`EVALSHA` cached script hash, falling back to `EVAL` if Redis restarted) so read-check-write steps stay atomic.
- Timestamps entries with Redis's own `TIME` clock; senders pass only `age` (milliseconds ago on their own clock), preventing clock-skew bugs between servers.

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

// Write a versioned entry (pass value = null to delete it with a tombstone):
val client = link.commands ?: return                                 // null while connecting or offline
when (val result = shared.assign(client, key = "welcome", age = 0L, value = payload)) {
    is Assigned.Taken -> saveLocalTimestamp(result.modified)         // local write won
    is Assigned.Newer -> applyRemote(result.held)                    // another server had a newer write
}

// Re-seed Redis after a flush using locally known entries:
shared.restore(client, Versioned(key = "welcome", modified = knownModified, value = payload))
```

> [!NOTE]
> `VersionedHash` stores each entry as `<modified>|<value>`. An empty value after `|` is a **tombstone** — a deletion marker that stops older servers from bringing deleted keys back. Because `""` is reserved for tombstones, passing `value = ""` throws `IllegalArgumentException`. Pass `value = null` to delete a key.

## Non-Blocking Offline Cache (`OfflineCache`)

Reading from a database takes milliseconds — an eternity on a Minecraft game thread, where every tick has only 50 ms. `OfflineCache<K, T>` (`com.xalitoria.util.cache`, in `util:common`) keeps recent database values in memory so instant callers (like PlaceholderAPI on a Folia region thread) never freeze the server.

- The first `get(key)` starts one background `load(key)` coroutine and immediately returns `null`.
- Later `get(key)` calls return an immutable `OfflineCache.Read<T>(value, at)` right away (`value == null` caches a missing row). When an entry is older than `maxAge()`, `get` returns the stale value and starts one background refresh.
- Local updates via `put(key, value)`, `invalidate(key)`, `invalidateAll()`, `forget(key)`, or `clear()` bump an internal version so slow in-flight database loads never overwrite newer local data.
- Call `sweep(keep = { it in onlineUuids })` on a timer to drop entries idle for `OfflineCache.IDLE_MINUTES` (`10` minutes). The cache caps itself at `maxEntries` (default `10_000`).

```kotlin
import com.xalitoria.util.cache.OfflineCache
import java.util.UUID

val cache = OfflineCache<UUID, Long>(
    scope = pluginScope,
    maxAge = { 60_000L },
    failed = { uuid, err -> logger.warning("Failed to load $uuid: ${err.message}") },
    load = { uuid -> database.inTransaction { fetchPlaytime(uuid) } },
)

// Safe to call directly on a Folia region thread:
val seconds = cache.get(player.uniqueId)?.value ?: 0L // 0L on first miss, cached value after

// Immediate local update:
cache.put(player.uniqueId, newSeconds)
```

## Leaderboard Periods (`Period`, `PeriodClock`, `Window`, `Snapshot`)

Instead of manually resetting counters at midnight (which is easy to mess up during crashes or restarts), Xali plugins store timestamped event rows and query a time window. `com.xalitoria.util.time` (`util:common`) computes those `[from, until)` timestamp ranges in UTC epoch milliseconds for you:

- **Calendar**: `DAY` (`day`), `WEEK` (`week`), `MONTH` (`month`), `YEAR` (`year`) — follows daylight saving time in your chosen `ZoneId` and `DayOfWeek`.
- **Rolling**: `ROLLING_DAY` (`rolling_day`, 24h), `ROLLING_WEEK` (`rolling_week`, 7d), `ROLLING_MONTH` (`rolling_month`, 30d), `ROLLING_YEAR` (`rolling_year`, 365d).
- **All-time**: `ALL` (`all`).

```kotlin
import com.xalitoria.util.time.Period
import com.xalitoria.util.time.PeriodClock
import com.xalitoria.util.time.Snapshot

// Empty timeZone uses ZoneId.systemDefault(); invalid names throw IllegalArgumentException naming key
val clock = PeriodClock.of(config.timeZone, config.weekStartsOn, key = "leaderboard")
val window = clock.window(Period.WEEK) // [from, until) in epoch ms (e.g. Mon 00:00 -> next Mon 00:00)

// Query rows inside this window:
// Table.selectAll().where { (Table.at greaterEq window.from) and (Table.at less window.until) }

// Split placeholder suffixes:
val split = Period.split("rolling_week_3_name") // Period.Split(ROLLING_WEEK, "3_name")

// Keep a cached board from showing yesterday's data after midnight:
val snapshot = Snapshot(window, entries)
val currentEntries = snapshot.at() // empty once window.isOver(now), until refreshed at clock.nextBoundary()
```

## See Also

- [Platform and Scheduling](Platform-and-Scheduling#paper-and-folia-scheduling-comxalitoriautilpaper) — switching back from database threads to Paper/Folia entity or region threads.
- [Troubleshooting](Troubleshooting) — fixes for SQLite, MariaDB, `YamlFile`, and Redis errors.
