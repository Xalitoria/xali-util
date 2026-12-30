# Troubleshooting

Common errors across the eight **XaliUtil** libraries, why they happen, and how to fix them.

## Build and Runtime

### JVM Targets and `UnsupportedClassVersionError`

**Why this happens:** Each XaliUtil module targets a specific Java version. If you call a newer JDK method inside an older-target module, compiling fails. If a test loads Java 25 bytecode (from Adventure 5.x or Paper 26.x) on an older Java runtime, Java's classloader throws `UnsupportedClassVersionError`.

**How to fix it:** Stick to APIs supported by the module's compile target, and make sure Java 25 is installed for `common`, `paper`, `velocity`, and plugin servers:

| Module | Compile Target | Test Runtime |
|---|---|---|
| `color` | Java 8 | Java 8 |
| `strings`, `link` | Java 11 | Java 11 |
| `database`, `redis` | Java 17 | Java 17 |
| `common`, `paper` | Java 11 | Java 25 |
| `velocity` | Java 17 | Java 25 |

## Config and Messages

### `YamlFile` Overwrites Comments or Fails to Parse

**Why this happens:** Calling `save()` right after `load()` rewrites `config.yml` and deletes every comment the admin wrote. YAML also rejects tab characters for indentation.

**How to fix it:** Never call `save()` after `load()`. `load()` already creates missing files from defaults. Use `loadOrBackup` on startup, `loadValidated` on `/reload`, and `logger.logConfigError(...)` to show the exact line and column of syntax errors:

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

### MiniMessage Injection and the `applyColors(true)` Bug

**Why this happens:** Putting player-typed text (nicknames, anvil-renamed items, ban reasons, PlaceholderAPI values) straight into a message lets players inject colors or `<click:run_command:...>` actions. Calling `applyColors(minify = true)` before MiniMessage parsing can also remove extra codes and merge nearby letters into a brand-new tag.

**How to fix it:**
1. Fill templates through `SafeFiller` (which runs `String.verbatim()` to strip nested codes like `&&aa` → `&a` and escape `<`).
2. Never call `applyColors(minify = true)` before MiniMessage parsing. (`Audience.send` skips minification on purpose.)
3. For partially formatted text like player chat, strip blocked codes and tags in a loop until the text stops changing, then call `escapeUnclosedTags()`.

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

## Databases and Redis

### SQLite Foreign Keys and `SQLITE_BUSY` Errors

**Why this happens:** SQLite turns foreign keys off by default on every new connection, so `ON DELETE CASCADE` does nothing. SQLite also allows only one writer at a time. Opening a multi-connection **connection pool** (a set of reusable database connections managed by **HikariCP**) causes writers to fight over the file lock and throw `SQLITE_BUSY`.

**How to fix it:** Always open SQLite through `Databases.openPool` (`com.xalitoria.util:database`). It forces `maximumPoolSize = 1` and configures every connection automatically:

```sql
PRAGMA foreign_keys = ON;
PRAGMA busy_timeout = 5000;
PRAGMA journal_mode = WAL;
PRAGMA synchronous = NORMAL;
PRAGMA temp_store = MEMORY;
```

### MariaDB Fails With `Unknown column` or `INFORMATION_SCHEMA` Errors

**Why this happens:** MySQL Connector/J asks the database for `INFORMATION_SCHEMA` metadata columns that MariaDB 11 removed, causing schema checks to fail on startup.

**How to fix it:** Set `database.type: mariadb` so `DatabaseConfig` uses `org.mariadb.jdbc.Driver` and `jdbc:mariadb://...`:

**File:** `config.yml` (bad — loads MySQL Connector/J against MariaDB 11)
```yaml
database:
  type: mysql
  remote:
    host: 127.0.0.1
    port: 3306
    database: myplugin
```

**File:** `config.yml` (good — loads `org.mariadb.jdbc.Driver`)
```yaml
database:
  type: mariadb
  remote:
    host: 127.0.0.1
    port: 3306
    database: myplugin
```

### Table Prefix Ignored or Rejected

**Why this happens:** **Exposed** (the Kotlin SQL library) locks in each `Table` object's SQL name the very first time that object is touched. On top of that, `DatabaseConfig.checkPrefix(...)` only **validates and returns** the prefix — it does **not** store it anywhere for you! Prefixes may only use letters, digits, and underscores (`[A-Za-z0-9_]*`). If you forget to store the returned prefix, or store it after touching a table, your tables keep the default prefix.

**How to fix it:** Call `DatabaseConfig.checkPrefix(...)` and assign the returned string to your own table holder (such as `Tables.prefix`) **before** referencing any Exposed `Table` object:

```kotlin
// Bad: either discards the returned prefix OR touches BalanceTable first
DatabaseConfig.checkPrefix(config.database.tablePrefix) // validated, but NOT stored anywhere!
Databases.migrate(db, BalanceTable)                     // BalanceTable already locked in the default prefix
Tables.prefix = config.database.tablePrefix             // too late!

// Good: validate AND store the prefix first, then touch Table objects
Tables.prefix = DatabaseConfig.checkPrefix(config.database.tablePrefix)
Databases.migrate(db, AccountTable, BalanceTable)
```

### `RedisLink` and `VersionedHash` Issues

**Why this happens:**
- `RedisLink.start()` connects in the background and sets `link.commands` only after every channel is subscribed. Reading `link.commands!!` right away throws a `NullPointerException`.
- `VersionedHash` reserves an empty string `""` for deletion tombstones (`<modified>|`), so passing `value = ""` throws `IllegalArgumentException`.
- Wrong ACL credentials (`WRONGPASS`, `NOAUTH`, `NOPERM`) cause login warnings and reconnect loops.

**How to fix it:** Wait for `Listener.connected()` before syncing, null-check `link.commands`, and pass `null` to delete a key:

```kotlin
// Bad: assumes instant connection and passes "" to delete a key
link.start()
shared.assign(link.commands!!, key = "motd", age = 0L, value = "") // NPE or IllegalArgumentException

// Good: sync in Listener.connected(), null-check commands, pass null to delete
val client = link.commands ?: return
shared.assign(client, key = "motd", age = 0L, value = null) // writes deletion tombstone
```

- Leave `redis.username` blank if your Redis server uses only a password without ACL users.
- Live Redis tests in `VersionedHashTest` run only when the `XALI_REDIS_TEST` environment variable is set.

## Folia Scheduling and Proxy Messaging

### Folia Thread Violations and Scheduler Pitfalls

**Why this happens:**
- Bukkit's `server.scheduler` does not exist on Folia (`UnsupportedOperationException`).
- `plugin.runTask { ... }` runs on Folia's global region, which owns no players or blocks (`IllegalStateException`).
- Folia rejects `0`-tick delays (so helpers clamp `0` to `1`), and `entity.runTask` returns `null` when an entity is already retired (removed or offline).

**How to fix it:** Schedule work on the thread that owns what you touch using the helpers in `com.xalitoria.util.paper`, and handle nullable `Entity` task returns (see [Platform and Scheduling](Platform-and-Scheduling#paper-and-folia-scheduling-comxalitoriautilpaper)):

```kotlin
// Bad: crashes on Folia (Bukkit scheduler is missing; global region owns no players or blocks)
plugin.server.scheduler.runTask(plugin, Runnable { player.heal(4.0) })
plugin.runTask { location.block.type = Material.AIR }

// Good: schedule on the thread that owns the entity, location, or sender
player.runTask(plugin) { player.heal(4.0) }
location.runTask(plugin) { location.block.type = Material.AIR }
sender.runOwned(plugin) { sender.sendMessage(report) }
```

### `SignedFrames.open` or `openWith` Always Returns `null`

**Why this happens:** `SignedFrames` checks every packet's **HMAC** signature (tamper-proof stamp), channel domain, clock time, size, and optional **replay protection** (which rejects duplicate copies of old packets). If any check fails, `open` and `openWith` quietly drop the packet and return `null`. Calling `seal` with a blank secret throws `IllegalArgumentException: There is no secret to sign with`.

**How to fix it:** Read Velocity's forwarding secret on both sides and check that it is not blank:

```kotlin
// Bad: hardcoded/mismatched secret or unguarded blank secret
val frames = SignedFrames(domain = "myplugin:main", replayProtection = true)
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

If frames still return `null`, check all six `SignedFrames` gates:

1. **Secret**: Paper requires `proxies.velocity.enabled: true` in `config/paper-global.yml`. Velocity checks `VELOCITY_FORWARDING_SECRET`, `forwarding-secret-file` in `velocity.toml`, then `forwarding.secret`.
2. **Version (`replayProtection`)**: Both sides must agree on `replayProtection` (`false` = v1 with 41-byte overhead; `true` = v2 with 49-byte overhead). A v2 receiver rejects v1 packets and vice versa.
3. **Domain and context**: Both sides must use the exact same `domain` string (such as `"myplugin:main"`) and the same per-call `context` string. Any mismatch fails signature verification.
4. **Replay rejection (v2)**: When `replayProtection = true`, each frame carries a one-time 8-byte nonce. Re-sending or duplicating the exact same sealed bytes within `maxSkewMillis` is rejected as a replay — call `seal` again for each new message.
5. **Clock skew**: The default time window is `60_000 ms` (`±1 minute`). Keep NTP or chrony synced on every host, or raise `maxSkewMillis`.
6. **Frame size and body layout**: Total size cannot exceed `maxFrame` (default `1024` bytes including 41-byte v1 or 49-byte v2 overhead; Bukkit caps plugin messages at `32,766` bytes). `openWith` also returns `null` on `IOException` (such as `EOFException`), so match writer/reader field order and keep opcodes append-only.

## See Also

- [Installation](Installation) — JVM targets, dependency setup, and publishing order.
- [Messages and Colors](Messages-and-Colors) — safe placeholders, escaping helpers, and color conversion.
- [Config and Data](Config-and-Data) — `YamlFile`, `util:database`, and `util:redis` setup.
- [Platform and Scheduling](Platform-and-Scheduling) — Folia schedulers and `SignedFrames` reference.
