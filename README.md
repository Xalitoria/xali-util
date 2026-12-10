# xali-util

**xali-util** is the family of libraries the Xali plugins share, split by platform so Velocity proxies and `common`
modules never pull Paper or Bukkit classes onto their classpath:

- [`common`](#usage) (`com.xalitoria.util:common`, Java 11) — platform-independent helpers: Adventure `Audience` and `Logger`
  messaging, `Pager`, `LocalizedPlaceholders`, `SafeFiller`, `YamlFile`, `DatabaseConfig`, `OfflineCache`, `ForwardingSecret`,
  leaderboard `Period`/`PeriodClock`, durations/ticks, and `com.xalitoria.util.serial.message` (`State`, `Recipient`, `StringList`).
- [`paper`](#usage) (`com.xalitoria.util:paper`, Java 11) — depends on `common` and adds Paper/Folia helpers: Folia-safe
  schedulers, Brigadier helpers, player/vanish visibility, built-in player/world/time placeholders, `Location`/`Vector`
  serializers, and relational Bukkit `Recipient` extensions.
- [`velocity`](#usage) (`com.xalitoria.util:velocity`, Java 17) — depends on `common` and adds Velocity proxy helpers:
  Brigadier command/permission helpers, scheduler and coroutine scope helpers, SLF4J logger formatting, and Velocity
  `Player` `Recipient` extensions.

Four sibling libraries live in this repository and are published on their own under `com.xalitoria`: [`color`](color/README.md),
[`link`](#link-signed-plugin-messages), [`database`](#database-opening-a-plugins-database) and
[`redis`](#redis-a-connection-that-is-kept-and-values-where-the-newest-save-wins).
Their packages are `com.xalitoria.util.color`, `com.xalitoria.util.link`, `com.xalitoria.util.database` and `com.xalitoria.util.redis`.

## Contents

- [Installation](#installation)
- [Usage](#usage), with the packages, reading a configuration file and scheduling on Paper and Folia
- [`link`](#link-signed-plugin-messages), [`database`](#database-opening-a-plugins-database) and [`redis`](#redis-a-connection-that-is-kept-and-values-where-the-newest-save-wins), the libraries that come with it
- [Development](#development)
- [See also](#see-also)

## Installation

### Requirements

- Java 11 or later at run time. The Paper-specific helpers need the Paper API on the classpath (`compileOnly`).
- `kotlinx.serialization`, kaml, coroutines and Adventure come with the library (`api`).

### Using the library

The plugins use `util` as published artifacts declared in the version catalog (`libs.xalicraft.util.common`,
`libs.xalicraft.util.paper`, and `libs.xalicraft.util.velocity` in `xali-gradle/libs.versions.toml`). A platform plugin
lists its platform artifact with `api(...)` (which re-exports `common`), so the server or proxy downloads it when the
plugin loads (see the [Gradle plugin](../xali-gradle/README.md#loading-libraries)):

**File** `chat/paper/build.gradle.kts`

```kotlin
dependencies {
    api(libs.xalicraft.util.paper)
}
```

**File** `friends/velocity/build.gradle.kts`

```kotlin
dependencies {
    api(libs.xalicraft.util.velocity)
}
```

**File** `friends/common/build.gradle.kts`

```kotlin
dependencies {
    compileOnly(libs.xalicraft.util.common)
}
```

`util:common` builds on [`color`](color/README.md), which lives in this repository (`util/color`) and is published on its own; its pom names the
`color` version it was built against.

In the workspace the plugins compile and test against the checked-out `util`, so a change to it is seen at once (see
[Live libraries](../README.md#live-libraries)). Outside the workspace they depend on the coordinates, so a change reaches
them only after it is published. To try one, publish it to the local Maven repository and build the plugin again:

```console
user $ ./gradlew publishToMavenLocal
```

After a release, raise the versions in `xali-gradle/libs.versions.toml`.

### Publishing

Publish `color` first, then `common`, then `paper`, `velocity`, and `database` (their POMs name the versions they were
built against). `link` and `redis` have no Xali dependency and can go at any time.

```console
user $ ./gradlew :util:color:publish :util:common:publish :util:paper:publish :util:velocity:publish :util:link:publish :util:database:publish :util:redis:publish
```

The artifact goes to `https://maven.xali.host/releases`. The credentials are read from the environment variables
`MAVEN_USER` and `MAVEN_TOKEN`, or the Gradle properties `maven.user` and `maven.token`. A release can be overwritten,
but a server that already downloaded it keeps its copy until `libraries/com/xalitoria/util/<part>/<version>` is deleted. Then raise
`xalicraft-util-common`, `xalicraft-util-paper`, and `xalicraft-util-velocity` in `xali-gradle/libs.versions.toml`.

## Usage

All packages are under `com.xalitoria.util`.

| Package | Module | Holds |
|---|---|---|
| `bukkit` | `paper` | Scheduler helpers that run on Paper and on Folia (see below), `Plugin.coroutineScope()` and `Plugin.runConsoleCommand()`, permission helpers (`Permissible.hasAnyPermission` and others), player lookup and visibility (`Server.findOnlinePlayer`, `findKnownPlayer`, `visiblePlayers`, `visiblePlayerNames`, `Player.isVanished`, `Player.isVisibleTo`, `CommandSender.seesVanished`, `OfflinePlayer.nameOrId`), the `SenderPlayer` and `TargetPlayer` aliases, and the Brigadier helpers `nextArg`, `orElse` (with `CommandResult.PASS()` as `1`, Brigadier's success, and `FAIL()` as `0`), `getPlayer`, `suggestMatching` and `Commands.register(plugin, ...)`, which warns about a command name that another plugin holds. |
| `bukkit.placeholder` | `paper` | `PlayerPlaceholder` and the player, time and world placeholders, see [Player placeholders](#player-placeholders). |
| `velocity` | `velocity` | Velocity Brigadier helpers (`CommandResult`, `nextArg`, `orElse`, `suggestMatching`, `PermissionSubject.hasOptionalPermission`/`hasPermission`/`hasAnyPermission`, `CommandManager.registerBrigadier`), `ProxyServer.runTask`/`runTaskLater`/`runTaskTimer`, `ProxyServer.findOnlinePlayer`, `velocityCoroutineScope`, and `forwardingSecret(dataDirectory)`. |
| `message` | `common` (`velocity` adds SLF4J) | `send`, `pass`, `info`, `warn` and `fail` for Adventure `Audience` and `java.util.logging.Logger` (and SLF4J `Logger` `send`, `pass`, `sendInfo`, `sendWarn`, `fail` in `util:velocity`), colored with `PASS_COLOR` and the others; `formatArgs` (`{0}`, `{1}`), `String.toComponent()`, `String.verbatim()`, `Pager`, `Placeholderable`, `LocalizedPlaceholders`, `TimeWords`, `PageMeta`, and `SafeFiller`. |
| `config` | `common` (`velocity` adds SLF4J) | `YamlFile<T>` (a YAML file read and written through kaml; missing files are created from defaults, unknown keys ignored, `loadValidated` validates before updating `data`), `ConfigErrors` / `ConfigLoadException` / `Logger.logConfigError` (clean line/column/key-path error formatting with source snippets, omitting stack traces unless debug is on), and `DatabaseConfig` (`DatabaseType`, `DatabaseSettings`, JDBC URL/driver). |
| `serial` | `common` (`paper` adds `Location`, `Vector`, Bukkit `Recipient`; `velocity` adds Velocity `Recipient`) | Serializers for `BigDecimal`, `UUID`, `Location`, `Vector`, and `serial.message` (`State`, `Recipient`, `StringList`) for configurable messages. |
| `kotlin` | `common` | Collection helpers such as `toggle` and `stringFilter`, `parseDuration(key, text)`, and `ticks { interval }`, a `Flow` that emits every interval and reads it again each cycle. |
| `time` | `common` | The periods of a leaderboard, see [Leaderboard periods](#leaderboard-periods). |
| `cache` | `common` | `OfflineCache<K, T>`: what a database holds of a key, kept in memory for what must not wait for it (a placeholder on a region thread). |
| `proxy` | `common` | `ForwardingSecret`: Velocity's forwarding secret as a server (`ofServer`, from `config/paper-global.yml`) and as the proxy (`ofProxy`, from the environment or `velocity.toml`). `Plugin.forwardingSecret()` (`paper`) and `forwardingSecret(dataDirectory)` (`velocity`) wrap it. |

### Leaderboard periods

`Period` is the stretch of time a leaderboard counts: the calendar `day`, `week`, `month` and `year` of the server's clock (this
week is the 25th, this year is 2026), the `rolling_day`, `rolling_week`, `rolling_month` and `rolling_year` (the last 24 hours, 7, 30 and
365 days, ending now), and `all`. `PeriodClock` turns one into a `Window` (`from` included, `until` not) in a time zone and with a
first day of the week; every plugin that ranks something over time reads the same window and asks its database for the rows whose
timestamp is in it, so no board is ever reset.

```kotlin
val clock = PeriodClock.of(config.timeZone, config.weekStartsOn)      // "" is the server's own zone; throws, naming the key, when wrong
val window = clock.window(Period.WEEK)                                // Monday 00:00 to next Monday 00:00 of the server's clock
Table.selectAll().where { (Table.at greaterEq window.from) and (Table.at less window.until) }

Period.split("rolling_week_3_name")                                   // Split(ROLLING_WEEK, "3_name"), for a placeholder
Snapshot(window, entries).at(now)                                     // empty once a calendar period has ended, until read again
```

A calendar day is 23 or 25 hours long where the clocks change, which is why a window is worked out for the moment it is asked and not kept.
`clock.nextBoundary()` is the next midnight, when a board that is kept in memory has to be read again.

**Filling a message**

`formatArgs` fills `{0}`, `{1}`. For named values that a language can format and reorder, use `LocalizedPlaceholders`: it has a locale and the
`TimeWords` of the language file, and a template says how each value is written.

```kotlin
val placeholders = LocalizedPlaceholders(localeOf(config.language), messages.words)
    .with("player", name).with("votes", 1234L).with("played", 3900L)

placeholders.fill("{player} has {votes|number} {votes|plural:vote,votes} and played {played|duration}")
// en-us: "Steve has 1,234 votes and played 1 hour 5 minutes"
// de-de, with German TimeWords: "Steve has 1.234 votes and played 1 Stunde, 5 Minuten"
```

| Format | Value | Writes |
|---|---|---|
| *(none)* | anything | `toString()` |
| `number`, `number:2` | a number | grouped by the locale, with at most that many decimals |
| `duration`, `duration:ms` | seconds, milliseconds | the words of `TimeWords`, "1 hour 5 minutes" |
| `plural:one,other` | a number | the first for 1, the second otherwise |
| `date`, `date:pattern` | milliseconds or an `Instant` | in UTC, with the locale's names; the default is `yyyy-MM-dd` |
| `upper`, `lower` | anything | in the locale's case |

A name without a value, and an unknown format, are left as written, so `{0}` still works in the same message. `LocalizedPlaceholders` is
a `Placeholderable`, with a prefix for the names. `TimeWords` is what a language file holds for the units of a time (`day`,
`days`... and the `separator`); XaliPlaytime, XaliRefer and XaliRedeem use it as their `words`, and XaliVote fills its messages with
`LocalizedPlaceholders`.

`SafeFiller` is what a plugin fills a message with: a `LocalizedPlaceholders` that makes every value but a number or a time `verbatim()`,
so a player's name or reason cannot bring a click action with it. `verbatim()` takes color codes and gradients out until none are left
(`&&aa` is a code inside a code) and escapes every `<` that could open a tag, also one that is not closed in the value, since a `->` of the
template or the next value would close it. `a < b` and `<3` are left alone. Its result is for MiniMessage. For text that keeps some
formatting, such as chat cut to what its writer may use, `escapeUnclosedTags()` leaves whole tags and escapes the open ones; strip such
text again for as long as stripping changes it. `fillExcept` leaves out the names of values that are formatted text the admin wrote. A paged
view takes a `PageMeta`, made from a `Pager` or from the count a database returned, through `fillPage`:

```kotlin
val page = PageMeta.of(count, requested, perPage)                     // page.offset is what the query skips
filler.fillPage(messages.header, page, "xaliexample top", "player" to name)
```

| Name | Holds |
|---|---|
| `{previous_page}`, `{current_page}`, `{next_page}`, `{last_page}` | page numbers, never outside the list |
| `{per_page}`, `{elements}` | how many to a page, and how many in all |
| `{command}` | the command that shows the list, without the page, for `<click:run_command:'/{command} {next_page}'>` |

**Player placeholders**

`player.placeholderable.setPlaceholders(text)` fills `{player_<name>}` (with another prefix, `setPlaceholders(text, "target_")`), and
`PlayerPlaceholder.set(player, text)` does it through the replaceable `parser`. The names are those of PlaceholderAPI's Player
expansion (`%player_<name>%`), so a text moves between the two. A value is only worked out when the text uses it, a name that is not
known is left as written, and a value that is not there is empty. Booleans are `true` or `false`. Call it on the player's thread.

The names of items (`item_in_hand_name`, `armor_<slot>_name`) keep their colors and have their `<` escaped: anyone can name an item on an
anvil.

| Group | Names |
|---|---|
| Who | `name`, `display_name` (`displayname`), `display_name_plain`, `list_name`, `custom_name`, `uuid`, `uuid_dashed` (`unique_id`), `ip`, `game_mode` (`gamemode`), `locale`, `locale_short`, `locale_country`, `locale_display_country`, `locale_display_name`, `client_brand` |
| Where | `world`, `world_type`, `x`, `y`, `z`, `x_long`, `y_long`, `z_long`, `yaw`, `pitch`, `direction`, `direction_xz`, `biome`, `biome_capitalized`, `light_level`, `block_underneath`, `compass_x`, `compass_y`, `compass_z`, `compass_world`, and `location_*` |
| Health | `health`, `health_rounded`, `health_scale`, `health_boost`, `has_health_boost`, `max_health`, `max_health_rounded`, `absorption`, `last_damage`, `food_level`, `saturation`, `max_air`, `remaining_air`, `no_damage_ticks`, `max_no_damage_ticks`, `has_potioneffect_<effect>` |
| Experience | `level`, `exp`, `exp_to_level`, `current_exp`, `total_exp` |
| State | `is_flying`, `is_sneaking`, `is_sprinting`, `is_on_ground`, `is_sleeping`, `is_conversing`, `is_dead`, `is_leashed`, `is_inside_vehicle`, `allow_flight`, `can_pickup_items`, `walk_speed`, `fly_speed`, `sleep_ticks`, `has_permission_<permission>` |
| Items | `item_in_hand`, `item_in_hand_name`, `item_in_hand_data`, `item_in_hand_durability`, `item_in_hand_level_<enchantment>`, the same for `item_in_offhand`, `armor_<helmet,chestplate,leggings,boots>_<name,data,durability>`, `has_empty_slot`, `empty_slots` |
| Time | `time`, `time_offset`, `world_time`, `world_time_12`, `world_time_24`, `thunder_duration`, `weather_duration`, `ticks_lived`, `seconds_lived`, `minutes_lived` |
| Connection | `ping`, `colored_ping`, `ping_<player>`, `colored_ping_<player>` (0 for a player who is not online) |

`offlinePlayer.placeholderable` has the ones that a player who is not online has too: `name`, `uuid`, `uuid_dashed`, `has_played_before`,
`online`, `is_whitelisted`, `is_banned`, `is_op`, `first_join` (`first_played`, in milliseconds), `first_join_date`
(`first_played_formatted`, `MM/dd/yy HH:mm:ss` in the server's time zone), `last_join`, `last_join_date` (and `last_played`,
`last_played_formatted`) and `bed_x`, `bed_y`, `bed_z` and `bed_world`.

Where the names were here before this list was made, they keep what they had, so a text that uses them does not change:

| Name | Here | PlaceholderAPI |
|---|---|---|
| `uuid` | Without dashes (`uuid_dashed` has them). | With dashes. |
| `absorption` | The amount, `0.0`. | A whole number. |
| `locale` | The language tag, `en-US`. | `en_US`. |
| `total_exp` | The points the player has now (also `current_exp`). | The total they ever earned. |
| `colored_ping` | Green up to 50 ms, yellow up to 100, red above; written with `§` codes. | The same, with colors and limits from its configuration. |
| `*_date` | `MM/dd/yy HH:mm:ss`, empty for a player who never played. | The pattern of its configuration. |

`server` and `servername` are not here, as PlaceholderAPI only answers them with a note that they moved.

**Reading a configuration file**

```kotlin
val config = YamlFile(dataPath.resolve("config.yml"), MainConfig.serializer(), ::MainConfig)
config.load()                       // strict load: writes defaults when missing, throws on parse error (for /reload)
config.loadOrBackup { bak, err ->   // startup/upgrade load: moves a broken/incompatible file to .bak and writes defaults
    logger.warning("Backed up broken config to ${bak.fileName}: ${err.message}")
}
config.data.language                // the current values
```

**Scheduling on Paper and Folia**

The Bukkit scheduler does not exist on Folia, where code must run on the thread that owns what it touches. The helpers
in `com.xalitoria.util.bukkit` use Paper's own global, region, entity and async schedulers, which Paper implements too,
so the same call runs on both (on Paper everything but the async ones is the main thread, a tick later). Pick by what the
code touches:

| Touches | Use | Runs on |
|---|---|---|
| One player or entity | `entity.runTask(plugin) { }`, `runTaskLater(plugin, ticks)`, `runTaskTimer(plugin, delay, period)` | The entity's thread (its region on Folia). Does nothing if it is gone. |
| The world at a place | `location.runTask(plugin) { }`, `runTaskLater`, `runTaskTimer` | The thread that owns that chunk. |
| Neither (console commands, plugin state) | `plugin.runTask { }`, `runTaskLater(ticks)`, `runTaskTimer(delay, period)` | The main thread; on Folia the global region, which owns no players or blocks. |
| No server state | `plugin.runTaskAsynchronously { }` and the `Later` and `Timer` variants | A worker thread. |
| A command sender, who may be the console | `sender.runOwned(plugin) { }`, `runOwnedLater(plugin, ticks)` | The player's own thread, or the global region for the console. |

The block receives a `TaskContext` (`cancel()`, `isCancelled`, `task`) and the call returns a Paper `ScheduledTask`, which
is nullable for the entity variants. Delays and periods are in ticks, and a delay of 0 means one tick, as Folia takes no 0.
Blocks of a repeating task run one at a time, and `cancel()` inside one stops it. A coroutine can wait for the global
region with `plugin.onGlobalThread { }`, which returns what the block returns.

> [!NOTE]
> Before 0.3.0, the helpers wrapped the Bukkit scheduler and returned a `BukkitTask`, which also gave a `taskId`. Callers
> that kept the `BukkitTask` or read `taskId` need a change.

## `link`: signed plugin messages

`com.xalitoria:link` (Java 11, nothing but the JDK and the Kotlin standard library) is what a plugin's halves use to talk
to each other over a plugin channel: the Paper half on each server and the Velocity half on the proxy. A client can send on
any plugin channel, so a message is only believed when it is signed with Velocity's forwarding secret (see
`ForwardingSecret` in `util`). It is its own library because the proxy halves and the `common` modules take nothing else.

A frame is the HMAC-SHA256 of the rest (32 bytes), a version byte, the time it was made (8 bytes, milliseconds since the epoch)
and the body, which is up to the plugin. `SignedFrames.open` gives the body only for a frame that is signed with the same
secret, is of this version, was made within a minute of now, so that a copy that was kept cannot be used later, and is no
bigger than the `maxFrame` the plugin allows. The proxy never opens a frame: `isFrame` is all it asks before it relays one.

```kotlin
private val frames = SignedFrames(maxFrame = 1024)

fun seal(secret: String, message: Sync): ByteArray = frames.sealWith(secret) { writeUTF(message.origin); writeByte(RELOAD) }

fun open(secret: String?, frame: ByteArray): Sync? = frames.openWith(secret, frame) { Sync.Reload(readUTF()) }
```

The numbers in a body are part of the wire format: only ever add to the end. `SignedFramesTest` covers the signature, a changed
byte anywhere, the minute either way, the size, and a body that ends too soon.

## `database`: opening a plugin's database

`com.xalitoria:database` (Java 17) opens a plugin's database the same way for every plugin. It depends on `util` for the
`database` section of the configuration (`DatabaseConfig`) and brings Exposed, HikariCP and the SQLite, MariaDB and MySQL
drivers, so a plugin that lists it with `api(...)` has them downloaded when it loads.

```kotlin
val source = Databases.openPool("XaliEco-DB", dataFolder, config.database, minimumRemotePool = 2)
val database = Databases.connect(source, retry = Databases.Retry(attempts = 8, minDelayMillis = 5, maxDelayMillis = 60))
Databases.migrate(database, AccountTable, BalanceTable) { statement -> debug("Schema statement: {0}", statement) }

val balance = database.inTransaction { BalanceTable.selectAll().count() }
```

| Function | What it does |
|---|---|
| `Databases.openPool` | A HikariCP pool for the `database` section. SQLite is one connection (it has a single writer) with foreign keys on for every connection, which SQLite does not do unless asked, so a cascade does nothing without it. MariaDB and MySQL get `pool-size` connections, at least `minimumRemotePool`. The pool connects when it is made, so a database that is down stops the plugin from enabling. |
| `Databases.connect` | The Exposed connection on a pool, with a `Retry` for a transaction the database gives up on (the victim of a deadlock). |
| `Databases.migrate` | Creates what is missing for the tables. Statements that change nothing run again on every start. |
| `Database.inTransaction` | A suspending transaction on `Dispatchers.IO`; one started inside it joins it. |

The prefix of the table names has to be known before a table object is first used, since they read it once: check it with
`DatabaseConfig.checkPrefix` and keep it where the tables can reach it. `DatabasesTest` covers the SQLite file, the foreign
keys and their cascade, migrating again, the thread a transaction runs on, and the size and driver of a remote pool.

## `redis`: a connection that is kept, and values where the newest save wins

`com.xalitoria:redis` (Java 17) is what a plugin needs of Redis, the same for each of them. It takes nothing from `util`
(the proxy halves take it without the rest) and brings Jedis, so a plugin that lists it with `api(...)` has it downloaded
when it loads. Only chat uses it so far: the other plugins talk through the proxy with [`link`](#link-signed-plugin-messages),
which needs a player online on the sending side, and Redis is for what has to reach a server with nobody on it.

| Class | What it is |
|---|---|
| `RedisConfig` | The `redis` section of a plugin's configuration: `enable`, `host`, `port`, `username`, `password`, `ssl` and the `prefix` that starts every key and channel. A plugin gives its own prefix (`RedisConfig(prefix = "xalichat")`); a setting that is only the plugin's goes beside the section, not in it. |
| `RedisLink` | A connection that is kept: it listens on channels, offers `commands` while it is connected, and retries (1 second, doubling up to 30) until it is closed. It uses two Redis connections, as a subscribed one can do nothing else. `Listener.connected` runs once the subscription is made, which is when nothing published from then on can be missed, so that is where to read what Redis holds. An outage is one warning and the retries are `debug`; a refused login says so. |
| `VersionedHash` | A hash of values in which the newest save of a key wins, and a channel told the key on every save. Redis says what time a save was: a sender gives only how long ago it saved and Redis counts back from its own clock, so a server with a wrong clock can neither win nor lose by it. The choice is made in a script inside Redis, so two saves at once can't both win. `assign` saves, `restore` offers what is already known (which refills a Redis that lost its data), `read` and `readAll` read. A removal is kept as a value with nothing in it (so a value can't be empty; `null` removes), so an old copy elsewhere can't bring the key back. |

```kotlin
val shared = VersionedHash("${config.prefix}:things", "${config.prefix}:things:changed")
val link = RedisLink(config, listOf(shared.channel), log, "xalithings-redis", "things are kept here until it is back", object : RedisLink.Listener {
    override fun connected() = pull()
    override fun message(channel: String, message: String) = pullOne(key = message)
})
link.start()

val client = link.commands ?: return                 // null while it is not connected
when (val result = shared.assign(client, "welcome", age = 0, value = text)) {
    is Assigned.Taken -> keep(result.modified)       // Redis's time for this save
    is Assigned.Newer -> use(result.held)            // somebody saved after this: take theirs
}
```

`VersionedHashTest` covers the form of a hash field, a login that is never answered, and, against a real Redis, that the newest save wins, that a removal is
kept, that `restore` refills a hash and that a link comes back after its subscription is killed. Those parts are skipped
unless `XALI_REDIS_TEST` is set (see the root README).

## Development

Sources are under `util/{common,paper,velocity}/kotlin/com/xalitoria/util` and tests under `util/{common,paper,velocity}/test`,
one directory per package listed in [Usage](#usage).

```console
user $ ./gradlew :util:test
```

The tests cover what needs no server, such as the parsing, the filtering, the pager and what the player placeholders write
(`PlayerPlaceholders`: directions, the clock, the ping color, dates and how names are found in a text), configuration error formatting and debug-gated logging (`ConfigErrorsTest`: kaml scalar/duplicate/missing/tab/enum errors, `loadValidated`, and `Logger.logConfigError`), the in-memory `OfflineCache` (`OfflineCacheTest`: the first request, an answer that never changes once handed out, reads that fail, `put` and `invalidate` against a read under way, and sweeping), where `ForwardingSecret` looks (`ForwardingSecretTest`), and the Velocity Brigadier/SLF4J/`Recipient` helpers (`VelocityHelpersTest`). `util:common` and `util:paper` target Java 11, and `util:velocity` targets Java 17 (all tests run on Java 25, which Adventure 5 and the Paper API need). Every plugin uses the public
helpers, so keep names and signatures stable: the plugins see a change only after a release and a version bump.

**Adding a helper**

1. Put it in the package that matches what it touches (`bukkit` for server types, `message` for text, `config` for files).
2. A helper that touches players or the world goes through the schedulers of `bukkit`, never the Bukkit scheduler,
   which Folia does not have.
3. Add a test that needs no server, and a row to the table above when it is a new area.
4. Release it, see [Releasing](../README.md#releasing), and raise the pin.

## See also

- [Public API Wiki](wiki/Public-API.md) — usage examples for messages, database, link, Redis, and schedulers
- [color](color/README.md) — the color library `util` builds on, in this repository
- [Gradle plugin](../xali-gradle/README.md) — how `api(...)` libraries are loaded
- [Root README](../README.md#releasing) — publishing and pins

## External resources

- [Paper scheduling](https://docs.papermc.io/paper/dev/scheduler/) — the schedulers the helpers wrap
- [kaml](https://github.com/charleskorn/kaml) — the YAML library behind `YamlFile`

## License

Copyright (C) 2026 Xalitoria. Licensed under the **GNU Lesser General Public License v3.0 or later** (`LGPL-3.0-or-later`), see [`LICENSE`](LICENSE).
