# xali-util

**xali-util** is the shared family of 8 Kotlin libraries used by Xalitoria's Minecraft plugins. Splitting it by platform keeps Paper and Bukkit classes off Velocity proxies and out of shared `common` modules.

| Artifact (`com.xalitoria.util:...`) | Version | Java | Package | What it provides |
|---|---:|---:|---|---|
| [`color`](color/README.md) | `0.4.0` | 8 | `com.xalitoria.util.color` | Parses, mixes, converts, and strips Minecraft color codes, hex codes, CMI gradients, and named colors (Adventure-free). |
| [`strings`](strings/README.md) | `0.1.0` | 11 | `com.xalitoria.util.strings` | Compile-time English message constants, `SafeFiller`, `LocalizedPlaceholders`, `TimeWords`, `Pager`/`PageMeta`, and MiniMessage escaping (Adventure-free). |
| `common` | `0.13.0` | 11 | `com.xalitoria.util.*` | Builds on `strings` and `color`; adds Adventure messaging, `YamlFile` configs, `DatabaseConfig`, `OfflineCache`, `ForwardingSecret`, leaderboard `Period`/`PeriodClock`, durations, and message serializers. |
| `paper` | `0.13.0` | 11 | `com.xalitoria.util.paper.*` | Builds on `common`; adds Folia-safe schedulers, Paper Brigadier command helpers, vanish-aware player lookups, built-in player placeholders, and `Location`/`Vector`/`BlockPos` serializers. |
| `velocity` | `0.13.0` | 17 | `com.xalitoria.util.velocity.*` | Builds on `common`; adds Velocity Brigadier command helpers, proxy schedulers, coroutine scopes, SLF4J messaging, and `Player` recipient extensions. |
| [`link`](#link-signed-plugin-messages) | `0.2.0` | 11 | `com.xalitoria.util.link` | JDK-only HMAC-SHA256 signed frames (`SignedFrames`) for Paper-to-Velocity plugin messaging. |
| [`database`](#database-opening-a-plugins-database) | `0.2.6` | 17 | `com.xalitoria.util.database` | Builds on `common`; opens HikariCP and Exposed database pools for SQLite, MariaDB, and MySQL with migrations and suspending transactions. |
| [`redis`](#redis-auto-reconnecting-client-and-versioned-hashes) | `0.1.3` | 17 | `com.xalitoria.util.redis` | Standalone Jedis reconnect loop (`RedisLink`) and newest-write-wins shared hash (`VersionedHash`). |

**AI assistance:** We use AI to help write code, tests, and docs. A human carefully reviews and tests everything before release.

> [!WARNING]
> **0.x.x library versions can change:** Every library in `xali-util` is on a `0.x.x` version. Public APIs and helpers can change cleanly on a minor bump with no backward-compatibility shims. Pin exact versions in the catalog and check the release notes or commit log before upgrading.

## Contents

- [Installation](#installation): [Requirements](#requirements), [Using the library](#using-the-library), [Publishing](#publishing)
- [Usage](#usage): [Leaderboard periods](#leaderboard-periods), [Filling a message](#filling-a-message), [Player placeholders](#player-placeholders), [Reading a configuration file](#reading-a-configuration-file), [Scheduling on Paper and Folia](#scheduling-on-paper-and-folia)
- [`link`: signed plugin messages](#link-signed-plugin-messages)
- [`database`: opening a plugin's database](#database-opening-a-plugins-database)
- [`redis`: auto-reconnecting client and versioned hashes](#redis-auto-reconnecting-client-and-versioned-hashes)
- [Troubleshooting](#troubleshooting)
- [Development](#development)
- [See also](#see-also)
- [External resources](#external-resources)
- [License](#license)

## Installation

### Requirements

Each artifact targets the lowest Java version its consumers need:

- **Java 8+:** `color`
- **Java 11+:** `strings`, `common`, `paper`, `link`
- **Java 17+:** `velocity`, `database`, `redis`

Platform helpers (`paper`, `velocity`) expect their server API on the classpath (`compileOnly`). `kotlinx.serialization`, `kaml` (the Kotlin YAML serializer), Kotlin coroutines, and Adventure come in transitively via `api(...)` dependencies on `common`.

### Using the library

Plugins reference these libraries through the shared version catalog (`libs.xali.util.*` in `xali-gradle/libs.versions.toml`). Add your platform library with `api(...)` so Paper or Velocity downloads it automatically when the plugin starts (see [Loading libraries](../xali-gradle/README.md#loading-libraries)):

**File** `chat/paper/build.gradle.kts`

```kotlin
dependencies {
    api(libs.xali.util.paper)
}
```

**File** `friends/velocity/build.gradle.kts`

```kotlin
dependencies {
    api(libs.xali.util.velocity)
}
```

**File** `friends/common/build.gradle.kts`

```kotlin
dependencies {
    compileOnly(libs.xali.util.common)
}
```

`util:common` builds on [`strings`](strings/README.md) and [`color`](color/README.md). Each library's POM records the exact sibling versions it was built against.

Inside the `xali` workspace, sibling plugins compile and test directly against your checked-out `util` sources (see [Live libraries](../README.md#live-libraries)). Outside the workspace, standalone builds resolve published coordinates. To test local changes from a standalone repo before releasing, publish locally to `~/.m2`:

```console
user $ ./gradlew :util:publishToMavenLocal    # from the xali workspace root
user $ ./gradlew publishToMavenLocal          # from a standalone xali-util checkout
```

### Publishing

Publish in bottom-up order so each POM's sibling dependency already exists on Maven: `color` -> `strings` -> `common` -> `paper`, `velocity`, and `database`. `link` and `redis` have no Xali dependencies and can publish in any order.

```console
user $ ./gradlew :util:color:publish :util:strings:publish :util:common:publish :util:paper:publish :util:velocity:publish :util:link:publish :util:database:publish :util:redis:publish
```

From a standalone `xali-util` checkout, run the same tasks without the `:util` prefix (`./gradlew :color:publish :strings:publish :common:publish ...`).

Artifacts upload to `https://maven.xali.host/releases` using `MAVEN_USER` and `MAVEN_TOKEN` (or Gradle properties `maven.user` and `maven.token`). Never overwrite an already-published version casually — servers cache downloaded jars under `libraries/com/xalitoria/util/<part>/<version>`. After releasing, bump the matching pins in `xali-gradle/libs.versions.toml`: `xali-util-color`, `xali-util-strings`, `xali-util-common`, `xali-util-paper`, `xali-util-velocity`, `xali-util-link`, `xali-util-database`, and `xali-util-redis`.

## Usage

All packages live under `com.xalitoria.util`. A few quick terms used below: **Brigadier** is Minecraft's command parser and tab-completion engine, **kaml** is the YAML library behind `YamlFile`, and a **relational recipient** is a configurable message that can show different text to the sender and the target player.

| Package | Artifact | What it holds |
|---|---|---|
| `paper` | `paper` | Folia-safe schedulers (see below), `Plugin.coroutineScope()`, `Plugin.runConsoleCommand()`, permission checks (`hasAnyPermission`), vanish-aware player lookup (`findOnlinePlayer`, `visiblePlayers`, `isVanished`, `isVisibleTo`, `seesVanished`), and Brigadier helpers (`nextArg`, `orElse`, `CommandResult`, `getPlayer`, `suggestMatching`, `suggestLastToken`, `withAndWithoutX`, `Commands.register`). |
| `paper.placeholder` | `paper` | `PlayerPlaceholder` and built-in player, world, and time placeholders (see [Player placeholders](#player-placeholders)). |
| `paper.message` | `paper` | Bukkit relational `Recipient` extensions (`toSender`, `toTarget`, `message`). |
| `paper.serial` | `paper` | Serializers and converters for Bukkit `Location`, `Vector`, and `BlockPos` (`LocationData`, `LocationSerializer`, `XLocation`, `VectorSerializer`, `XVector`, `blockPos`, `BlockPos.toLocation`, `toCenterLocation`, `toPaperPosition`, `toJoml`, `blockIn`, `Block.position`). |
| `velocity` | `velocity` | Velocity Brigadier helpers (`CommandResult`, `nextArg`, `orElse`, `suggestMatching`, `registerBrigadier`), permission checks (`hasOptionalPermission`, `hasPermission`, `hasAnyPermission`), `ProxyServer.runTask`/`runTaskLater`/`runTaskTimer`, `findOnlinePlayer`, `velocityCoroutineScope`, and `forwardingSecret(dataDirectory)`. |
| `velocity.config` | `velocity` | SLF4J `Logger.logConfigError(...)`. |
| `velocity.message` | `velocity` | SLF4J `Logger` messaging (`send`, `pass`, `sendInfo`, `sendWarn`, `fail`) and Velocity `Player` `Recipient` extensions (`toSender`, `toTarget`, `message`). |
| `strings` | `strings` | Compile-time English constants (`Heading`, `CommandMessages`, `PeriodLabels`, `ValidationMessages`, `TimeUnitLabels`), `SafeFiller`, `LocalizedPlaceholders`, `TimeWords`, `localeOf`, `Pager`, `PageMeta`, `Placeholderable`, `formatArgs`, `verbatim()`, `escapeTagOpenings()`, and `escapeUnclosedTags()`. |
| `message` | `common` | Colored messaging (`send`, `pass`, `info`, `warn`, `fail`) for Adventure `Audience` and `java.util.logging.Logger`, `String.toComponent()`, and `Audience.send(message, LocalizedPlaceholders)`. |
| `config` | `common` | `YamlFile<T>` (creates missing files from defaults, ignores unknown keys, supports `loadValidated`), clean line/column YAML error reports (`ConfigErrors`, `ConfigLoadException`, `logConfigError`), and `DatabaseConfig` (`DatabaseType`, `DatabaseSettings`). |
| `serial` | `common` | Serializers for `BigDecimal`, `UUID`, and platform-independent `BlockPos`, plus `serial.message` (`State`, `Recipient`, `StringList`). |
| `kotlin` | `common` | Collection helpers (`toggle`, `stringFilter`), `parseDuration(key, text)`, and `ticks { interval }` (a `Flow` that re-reads its interval each tick cycle). |
| `time` | `common` | Leaderboard time windows (see [Leaderboard periods](#leaderboard-periods)). |
| `cache` | `common` | `OfflineCache<K, T>` — in-memory cache of database values for code that cannot block (such as placeholders on a region thread). |
| `proxy` | `common` | `ForwardingSecret` — reads Velocity's forwarding secret on Paper (`ofServer`, from `config/paper-global.yml`) and on Velocity (`ofProxy`, from environment or `velocity.toml`). |

### Leaderboard periods

`Period` defines the time range a leaderboard counts:

- **Calendar periods:** `day`, `week`, `month`, and `year` in the server's time zone (for example, `week` starts at 00:00 on your configured first day of the week, and `year` starts January 1 at 00:00).
- **Rolling periods:** `rolling_day`, `rolling_week`, `rolling_month`, and `rolling_year` (the past 24 hours, 7 days, 30 days, or 365 days ending right now).
- **All time:** `all`.

`PeriodClock` turns any `Period` into a `Window` (`from` inclusive, `until` exclusive). Every plugin queries its event table for rows inside that window, so leaderboards never need manual resets.

```kotlin
// Empty zone uses the server's default zone; throws a message naming the config key if invalid
val clock = PeriodClock.of(zone = "", weekStartsOn = "MONDAY")
val window = clock.window(Period.WEEK)

// Query any Exposed event table whose timestamp column is UTC epoch milliseconds
EventTable.selectAll().where { (EventTable.at greaterEq window.from) and (EventTable.at less window.until) }

Period.split("rolling_week_3_name") // Split(ROLLING_WEEK, "3_name") for PlaceholderAPI
Snapshot(window, entries).at(now)   // Returns empty once a calendar period rolls over
```

Because daylight saving time makes some calendar days 23 or 25 hours long, always compute the window for the current instant rather than caching its length. `clock.nextBoundary()` gives the next midnight so cached boards know when to refresh.

### Filling a message

Use `formatArgs` (`{0}`, `{1}`) only for internal debug logs. For player-facing text that translators can reorder and format for their language, use `LocalizedPlaceholders` or `SafeFiller`:

```kotlin
val placeholders = LocalizedPlaceholders(localeOf(config.language), messages.words)
    .with("player", name)
    .with("votes", 1234L)
    .with("played", 3900L)

placeholders.fill("{player} has {votes|number} {votes|plural:vote,votes} and played {played|duration}")
// en-us: "Steve has 1,234 votes and played 1 hour 5 minutes"
// de-de (with German TimeWords): "Steve has 1.234 votes and played 1 Stunde, 5 Minuten"
```

| Format | Input value | Output |
|---|---|---|
| *(none)* | anything | `toString()` |
| `number`, `number:2` | a number | Grouped for the locale, with up to that many decimal places |
| `duration`, `duration:ms` | seconds or milliseconds | Words from `TimeWords` (for example, `"1 hour 5 minutes"`) |
| `plural:one,other` | a number | `one` when the number is `1`, `other` otherwise |
| `date`, `date:pattern` | epoch milliseconds or `Instant` | UTC date formatted for the locale (default `yyyy-MM-dd`) |
| `upper`, `lower` | anything | Locale-aware uppercase or lowercase |

Unknown placeholder names and unknown format specs are left untouched, so legacy `{0}` placeholders still work in the same template. `TimeWords` stores the localized duration unit words (`day`, `days`, ..., `separator`) in a plugin's language file.

**Always use `SafeFiller` for player-facing messages.** It wraps `LocalizedPlaceholders` and automatically runs `verbatim()` on every text value (numbers and durations stay formatted):

- `verbatim()` strips nested color codes and CMI gradients until nothing changes (`&&aa` cannot smuggle a code through), then escapes any `<` that could open a MiniMessage tag — even unclosed ones that a later `>` might close. Plain math or hearts like `a < b` and `<3` stay readable.
- `escapeUnclosedTags()` is for chat messages that allow some formatting: it keeps valid tags while escaping broken or half-open ones.
- `fillExcept` skips `verbatim()` for specific keys that hold admin-written formatted text (like a crate display name).
- `fillPage` fills pagination headers from a `PageMeta`:

```kotlin
val page = PageMeta.of(count, requested, perPage) // page.offset tells SQL how many rows to skip
filler.fillPage(messages.header, page, "xaliexample top", "player" to name)
```

| Token | Value |
|---|---|
| `{previous_page}`, `{current_page}`, `{next_page}`, `{last_page}` | Clamped 1-based page numbers |
| `{per_page}`, `{elements}` | Items per page and total matching items |
| `{command}` | Command prefix without the page number (for `<click:run_command:'/{command} {next_page}'>`) |

### Player placeholders

`player.placeholderable.setPlaceholders(text)` replaces `{player_<name>}` tokens (pass another prefix like `"target_"` for `{target_<name>}`), and `PlayerPlaceholder.set(player, text)` runs the same lookup through a swappable `parser`. Names match PlaceholderAPI's Player expansion (`%player_<name>%`) so templates move cleanly between them.

Values are computed lazily only when the text uses them. Unknown names stay as written, missing values become empty, and booleans print `true` or `false`. Call this on the player's owning thread. Item names (`item_in_hand_name`, `armor_<slot>_name`) keep their colors while escaping `<`, because players can rename items on an anvil.

| Group | Names |
|---|---|
| Who | `name`, `display_name` (`displayname`), `display_name_plain`, `list_name`, `custom_name`, `uuid`, `uuid_dashed` (`unique_id`), `ip`, `game_mode` (`gamemode`), `locale`, `locale_short`, `locale_country`, `locale_display_country`, `locale_display_name`, `client_brand` |
| Where | `world`, `world_type`, `x`, `y`, `z`, `x_long`, `y_long`, `z_long`, `yaw`, `pitch`, `direction`, `direction_xz`, `biome`, `biome_capitalized`, `light_level`, `block_underneath`, `compass_x`, `compass_y`, `compass_z`, `compass_world`, `location_*` |
| Health | `health`, `health_rounded`, `health_scale`, `health_boost`, `has_health_boost`, `max_health`, `max_health_rounded`, `absorption`, `last_damage`, `food_level`, `saturation`, `max_air`, `remaining_air`, `no_damage_ticks`, `max_no_damage_ticks`, `has_potioneffect_<effect>` |
| Experience | `level`, `exp`, `exp_to_level`, `current_exp`, `total_exp` |
| State | `is_flying`, `is_sneaking`, `is_sprinting`, `is_on_ground`, `is_sleeping`, `is_conversing`, `is_dead`, `is_leashed`, `is_inside_vehicle`, `allow_flight`, `can_pickup_items`, `walk_speed`, `fly_speed`, `sleep_ticks`, `has_permission_<permission>` |
| Items | `item_in_hand`, `item_in_hand_name`, `item_in_hand_data`, `item_in_hand_durability`, `item_in_hand_level_<enchantment>`, same for `item_in_offhand`, `armor_<helmet,chestplate,leggings,boots>_<name,data,durability>`, `has_empty_slot`, `empty_slots` |
| Time | `time`, `time_offset`, `world_time`, `world_time_12`, `world_time_24`, `thunder_duration`, `weather_duration`, `ticks_lived`, `seconds_lived`, `minutes_lived` |
| Connection | `ping`, `colored_ping`, `ping_<player>`, `colored_ping_<player>` (`0` if offline) |

`offlinePlayer.placeholderable` supports offline fields too: `name`, `uuid`, `uuid_dashed`, `has_played_before`, `online`, `is_whitelisted`, `is_banned`, `is_op`, `first_join` (`first_played`, ms), `first_join_date` (`first_played_formatted`), `last_join`, `last_join_date` (`last_played`, `last_played_formatted`), and `bed_x`, `bed_y`, `bed_z`, `bed_world`.

A few names differ slightly from PlaceholderAPI for historical consistency:

| Name | `xali-util` | PlaceholderAPI |
|---|---|---|
| `uuid` | No dashes (`uuid_dashed` includes dashes) | With dashes |
| `absorption` | Decimal (`0.0`) | Whole number |
| `locale` | Hyphenated tag (`en-US`) | Underscored (`en_US`) |
| `total_exp` | Current experience points (same as `current_exp`) | Total lifetime experience |
| `colored_ping` | Green `<= 50 ms`, yellow `<= 100 ms`, red above (`§` codes) | Configurable thresholds and colors |
| `*_date` | `MM/dd/yy HH:mm:ss` (empty if never played) | Configurable pattern |

`server` and `servername` are intentionally omitted because PlaceholderAPI deprecated them.

### Reading a configuration file

```kotlin
val config = YamlFile(dataPath.resolve("config.yml"), MainConfig.serializer(), ::MainConfig)
config.load()                       // Strict load: creates defaults if missing, throws on error (best for /reload)
config.loadOrBackup { bak, err ->   // Startup load: backs up broken files to .bak and writes clean defaults
    logger.warning("Backed up broken config to ${bak.fileName}: ${err.message}")
}
val lang = config.data.language
```

### Scheduling on Paper and Folia

Folia removes the old Bukkit scheduler because each region of the world runs on its own thread. The helpers in `com.xalitoria.util.paper` wrap Paper's global, region, entity, and async schedulers so the same code runs cleanly on both Paper and Folia:

| What your code touches | Helper to call | Where it runs |
|---|---|---|
| One player or entity | `entity.runTask(plugin) { }`, `runTaskLater(plugin, ticks)`, `runTaskTimer(plugin, delay, period)` | The entity's owning thread (skipped if the entity is gone). |
| World or blocks at a spot | `location.runTask(plugin) { }`, `runTaskLater`, `runTaskTimer` | The thread that owns that chunk's region. |
| Console or plugin state only | `plugin.runTask { }`, `runTaskLater(ticks)`, `runTaskTimer(delay, period)` | Main thread on Paper; global region on Folia (never touch players/blocks here). |
| No server state (DB, HTTP, files) | `plugin.runTaskAsynchronously { }` (plus `Later` and `Timer`) | Async worker thread. |
| A `CommandSender` (player or console) | `sender.runOwned(plugin) { }`, `runOwnedLater(plugin, ticks)` | The player's thread, or the global region for console. |

Each lambda receives a `TaskContext` (`cancel()`, `isCancelled`, `task`) and returns Paper's `ScheduledTask` (nullable for entity tasks if the entity is already removed). Delays and periods are in ticks; a `0` delay runs after 1 tick because Folia forbids `0`. Repeating tasks never overlap, and coroutines can hop onto the global thread with `plugin.onGlobalThread { }`.

## `link`: signed plugin messages

`com.xalitoria.util:link` (Java 11, JDK and Kotlin standard library only) lets a plugin's Paper server half and Velocity proxy half talk safely over Minecraft plugin channels.

Because any Minecraft client can send arbitrary bytes on a plugin channel, every frame is signed with Velocity's forwarding secret (`ForwardingSecret` in `common`). Keeping `link` separate lets `common` and proxy modules depend on it without pulling in Paper, Adventure, or database libraries.

Each v1 frame contains: a 32-byte HMAC-SHA256 signature (tamper-proof hash), a 1-byte version (`1`), an 8-byte UTC epoch-millisecond timestamp, and the plugin's body bytes. `SignedFrames.open` rejects frames with a bad signature, wrong version, timestamp more than 60 seconds away from now (blocking stale replays), or size over `maxFrame`. Turn on `replayProtection = true` for v2 frames (adds an 8-byte random nonce and seen-MAC cache so a captured packet cannot be replayed even inside the 60-second window), and set `domain` or per-frame `context` to bind signatures to one plugin channel. A proxy relay only needs `isFrame` and never has to decrypt or decode the payload.

```kotlin
private val frames = SignedFrames(maxFrame = 1024, domain = "xaliexample:main", replayProtection = true)

fun seal(secret: String, message: Sync): ByteArray =
    frames.sealWith(secret) { writeByte(RELOAD); writeUTF(message.origin) }

fun open(secret: String?, frame: ByteArray): Sync? =
    frames.openWith(secret, frame) { if (readUnsignedByte() == RELOAD) Sync.Reload(readUTF()) else null }
```

Opcode numbers in a frame body are part of the wire protocol — append new opcodes at the end and never renumber old ones.

## `database`: opening a plugin's database

`com.xalitoria.util:database` (Java 17) gives every plugin one uniform way to connect to SQLite, MariaDB, or MySQL. It depends on `common` for `DatabaseConfig` and pulls in Exposed, HikariCP, and the three JDBC drivers so plugins using `api(libs.xali.util.database)` get them downloaded at startup.

```kotlin
val source = Databases.openPool("XaliEco-DB", dataFolder, config.database, minimumRemotePool = 2)
val database = Databases.connect(source, retry = Databases.Retry(attempts = 8, minDelayMillis = 5, maxDelayMillis = 60))
Databases.migrate(database, AccountTable, BalanceTable) { statement -> debug("Schema statement: {0}", statement) }

val count = database.inTransaction { BalanceTable.selectAll().count() }
```

| Function | What it does |
|---|---|
| `Databases.openPool` | Builds a HikariCP pool from `DatabaseConfig`. SQLite uses a single connection with `foreign_keys = ON` enabled automatically. MariaDB and MySQL open `pool-size` connections (at least `minimumRemotePool`). Fails fast on startup if the database is unreachable. |
| `Databases.connect` | Wraps the pool in an Exposed `Database` with automatic retries for deadlock victims. |
| `Databases.migrate` | Creates missing tables and columns safely on startup. |
| `Database.inTransaction` | Runs a suspending transaction on `Dispatchers.IO`; nested calls join the active transaction. |

Validate your table prefix with `DatabaseConfig.checkPrefix` before touching any Exposed table object, because tables read their prefix once on first access.

## `redis`: auto-reconnecting client and versioned hashes

`com.xalitoria.util:redis` (Java 17) provides shared Redis/Valkey helpers with Jedis bundled via `api(...)`. It has no dependency on `util:common`, so lightweight proxy modules can depend on it alone. Unlike [`link`](#link-signed-plugin-messages) (which requires at least one online player on the sending server), Redis can reach empty servers too.

| Class | What it does |
|---|---|
| `RedisConfig` | Serializable `redis:` config block (`enable`, `host`, `port`, `username`, `password`, `ssl`, `prefix`). Plugins set their own default prefix (such as `RedisConfig(prefix = "xalichat")`). |
| `RedisLink` | Keeps a Redis connection alive automatically. Uses two connections (one for pub/sub live broadcasts, one for commands) and backs off from 1 s up to 30 s on disconnects. Calls `Listener.connected` right after subscribing so you can safely pull state without missing updates. |
| `VersionedHash` | Stores key/value entries in a Redis hash where the newest save always wins, and notifies subscribers on a pub/sub channel. Uses a Lua script and Redis's own clock (callers send only the entry's age), so skewed server clocks cannot corrupt state. Deletions write an empty tombstone (an empty marker recording a deletion; real values must be non-empty and `null` deletes) so stale servers cannot resurrect deleted keys. |

```kotlin
val shared = VersionedHash("${config.prefix}:things", "${config.prefix}:things:changed")
val link = RedisLink(
    config,
    listOf(shared.channel),
    log,
    "xalithings-redis",
    "things are kept here until Redis is back",
    object : RedisLink.Listener {
        override fun connected() = pull()
        override fun message(channel: String, message: String) = pullOne(key = message)
    },
)
link.start()

val client = link.commands ?: return // null while disconnected
when (val result = shared.assign(client, "welcome", age = 0, value = text)) {
    is Assigned.Taken -> keep(result.modified) // Redis timestamp for this save
    is Assigned.Newer -> use(result.held)      // Another server saved more recently
}
```

## Troubleshooting

### Redis tests are skipped

`VersionedHashTest` skips live Redis checks unless `XALI_REDIS_TEST=host:port` (and `XALI_REDIS_PASSWORD` if needed) is set in your environment. See the [root README](../README.md#tests) for a one-line Docker command.

### Standalone builds cannot find an updated `util` library

Inside the `xali` workspace, sibling plugins read your checked-out `util` code automatically. When building a plugin repo on its own, publish your local changes first with `./gradlew :util:publishToMavenLocal` (workspace) or `./gradlew publishToMavenLocal` (inside `util/`).

### A server keeps loading an old `util` jar after a re-publish

Paper and Velocity cache downloaded libraries under `libraries/com/xalitoria/util/<part>/<version>`. Always bump the version instead of overwriting a published release.

## Development

Sources live under `util/{color,strings,common,paper,velocity,link,database,redis}/kotlin/com/xalitoria/util` and tests live under `util/<module>/test/`.

```console
user $ ./gradlew :util:test    # from the xali workspace root
user $ ./gradlew test          # from a standalone xali-util checkout
```

`color` (Java 8) and `strings` (Java 11) run tests on their target JVMs. `common`, `paper`, and `velocity` compile for Java 11/17 and run tests on Java 25 (needed by Adventure 5 and the Paper API).

| Module | Test files | Covers |
|---|---|---|
| `color` | `Common`, `Component`, `Golden`, `Resolvers`, `Benchmark` | Legacy/hex/named/CMI conversions, MiniMessage negation tags, golden snapshot, and resolver delegation. |
| `strings` | `StringsTest`, `LocalizedPlaceholdersTest`, `SafeFillerTest`, `PageMetaTest` | Compile-time constants, locale formatting, `SafeFiller` escaping, and 1-based pagination. |
| `common` | `BlockPosTest`, `CommonHelpersTest`, `ConfigErrorsTest`, `ForwardingSecretTest`, `InjectionTest`, `OfflineCacheTest`, `Periods` | `BlockPos` math, YAML error formatting, forwarding secrets, MiniMessage injection defenses, `OfflineCache` concurrency, and `PeriodClock` windows. |
| `paper` | `BlockPosPaperTest`, `PaperHelpersTest`, `PlayerPlaceholders` | Bukkit/Paper/JOML `BlockPos` conversions, Brigadier/permission helpers, and player placeholders. |
| `velocity` | `VelocityHelpersTest` | Velocity Brigadier, SLF4J messaging, and `Recipient` helpers. |
| `link` | `SignedFramesTest` | HMAC signatures, tampering, 60-second replay window, max frame size, and truncated frames. |
| `database` | `DatabasesTest` | SQLite file creation, foreign-key cascades, migrations, coroutine thread dispatch, and remote pool sizing. |
| `redis` | `VersionedHashTest` | Hash encoding, failed auth handling, and (with `XALI_REDIS_TEST`) live newest-write-wins, tombstones, `restore`, and reconnects. |

**Adding a helper**

1. Place it in the subproject matching its platform (`color`, `strings`, `common`, `paper`, `velocity`, `link`, `database`, or `redis`).
2. Never call Bukkit's scheduler from `paper`; always use the Folia-safe schedulers in `com.xalitoria.util.paper`.
3. Add a pure unit test that runs without a server and update the tables above.
4. Release in bottom-up order (see [Publishing](#publishing)) and raise the matching pins in `xali-gradle/libs.versions.toml`.

## See also

- [Public API Wiki](wiki/Public-API.md) — full usage examples for messages, database, link, Redis, and schedulers (plus [Wiki Home](wiki/Home.md))
- [`xali-color`](color/README.md) — Java 8 Minecraft color parser and stripper
- [`xali-strings`](strings/README.md) — Java 11 compile-time constants and `SafeFiller`
- [Gradle plugin](../xali-gradle/README.md) — how `api(...)` libraries load at startup
- [Root README](../README.md#releasing) — workspace release steps and catalog pins

## External resources

- [Paper scheduling](https://docs.papermc.io/paper/dev/scheduler/) — the global, region, entity, and async schedulers wrapped by `paper`
- [kaml](https://github.com/charleskorn/kaml) — the YAML serializer behind `YamlFile`

## License

Copyright (C) 2026 Xalitoria. Licensed under the **Mozilla Public License Version 2.0** (`MPL-2.0`), see [`LICENSE`](LICENSE).

> [!NOTE]
> `color` (and transitively `strings`, `common`, `paper`, `velocity`, and `database`) depends on [Mixbox](https://github.com/scrtwpns/mixbox), which is licensed under **CC BY-NC 4.0** (non-commercial use only). See [`color/README.md`](color/README.md#license) for details.
