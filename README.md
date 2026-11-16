# xali-util

**xali-util** is the library the Xali plugins share: Bukkit helpers, message sending and formatting, YAML configuration
files, kotlinx.serialization serializers for Bukkit and JDK types, and Brigadier command helpers. It is published as
`com.xalitoria:util` and targets Java 11.

## Contents

- [Installation](#installation)
- [Usage](#usage), with the packages, reading a configuration file and scheduling on Paper and Folia
- [Development](#development)
- [See also](#see-also)

## Installation

### Requirements

- Java 11 or later at run time. The Paper-specific helpers need the Paper API on the classpath (`compileOnly`).
- `kotlinx.serialization`, kaml, coroutines and Adventure come with the library (`api`).

### Using the library

The plugins use `util` as a published artifact, declared in the version catalog (`libs.xalicraft.util` in
`xali-gradle/libs.versions.toml`). A plugin lists it with `api(...)`, so the server downloads it when the plugin loads (see the
[Gradle plugin](../xali-gradle/README.md#loading-libraries)):

**File** `chat/paper/build.gradle.kts`

```kotlin
dependencies {
    api(libs.xalicraft.util)
}
```

`util` itself uses [`color`](../color/README.md) by coordinates (`libs.xalicraft.color`).

In the workspace the plugins compile and test against the checked-out `util`, so a change to it is seen at once (see
[Live libraries](../README.md#live-libraries)). Outside the workspace they depend on the coordinates, so a change reaches
them only after it is published. To try one, publish it to the local Maven repository and build the plugin again:

```console
user $ ./gradlew publishToMavenLocal
```

After a release, raise the version in `xali-gradle/libs.versions.toml`.

### Publishing

Publish `color` first: the pom of `util` names the `color` version it was built against.

```console
user $ ./gradlew :util:publish
```

The artifact goes to `https://maven.xali.host/releases`. The credentials are read from the environment variables
`MAVEN_USER` and `MAVEN_TOKEN`, or the Gradle properties `maven.user` and `maven.token`. A release can be overwritten,
but a server that already downloaded it keeps its copy until `libraries/com/xalitoria/util/<version>` is deleted. Then raise
`xalicraft-util` in `xali-gradle/libs.versions.toml`.

## Usage

All packages are under `com.xalitoria.util`.

| Package | Holds |
|---|---|
| `bukkit` | Scheduler helpers that run on Paper and on Folia (see below), `Plugin.coroutineScope()` and `Plugin.runConsoleCommand()`, permission helpers (`Permissible.hasAnyPermission` and others), player lookup (`Server.findOnlinePlayer`, `findKnownPlayer`, `OfflinePlayer.nameOrId`), the `SenderPlayer` and `TargetPlayer` aliases, and the Brigadier helpers `nextArg`, `orElse` (with `CommandResult.PASS()` as `1`, Brigadier's success, and `FAIL()` as `0`), `getPlayer`, `suggestMatching` and `Commands.register(plugin, ...)`, which warns about a command name that another plugin holds. |
| `bukkit.placeholder` | `PlayerPlaceholder` and the time and world placeholders. |
| `message` | `send`, `pass`, `info`, `warn` and `fail` for `CommandSender` and `Logger` (colored with `PASS_COLOR` and the others), `formatArgs` (`{0}`, `{1}`), `String.toComponent()`, `String.verbatim()` (text that shows as written when it is a message argument), `Pager`, `Placeholderable`, and `LocalizedPlaceholders` and `TimeWords`, the named and localized values below. |
| `config` | `YamlFile<T>`: a YAML file read and written through kaml. Missing files are created from the defaults, unknown keys are ignored, and defaults are written out. |
| `config` (database) | `DatabaseConfig`: the `database` section of a plugin's configuration (type, table prefix, SQLite file, MariaDB/MySQL login), with `DatabaseType`, the `DatabaseSettings` interface for plugins that add settings of their own, and the JDBC URL and driver class of a server. It only holds settings; connecting is up to the plugin. |
| `serial` | Serializers for `BigDecimal`, `Location`, `Vector` and `UUID`, and `message` (`State`, `Recipient`, `StringList`) for configurable messages. |
| `kotlin` | Collection helpers such as `toggle` and `stringFilter`, and `parseDuration(key, text)`, which reads `30s`, `5m` or `1h 30m` from a configuration file and names the setting when it is wrong. |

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

**Reading a configuration file**

```kotlin
val config = YamlFile(dataPath.resolve("config.yml"), MainConfig.serializer(), ::MainConfig)
config.load()                       // writes the defaults when the file is missing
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

## Development

Sources are under `util/kotlin/com/xalitoria/util` and tests under `util/test`, one directory per package listed in
[Usage](#usage).

```console
user $ ./gradlew :util:test
```

The tests cover what needs no server, such as the parsing, the filtering and the pager. `util` is a plain Java 11 library,
so avoid APIs newer than Java 11 (its tests run on Java 25, which the Paper API needs). Every plugin uses the public
helpers, so keep names and signatures stable: the plugins see a change only after a release and a version bump.

**Adding a helper**

1. Put it in the package that matches what it touches (`bukkit` for server types, `message` for text, `config` for files).
2. A helper that touches players or the world goes through the schedulers of `bukkit`, never the Bukkit scheduler,
   which Folia does not have.
3. Add a test that needs no server, and a row to the table above when it is a new area.
4. Release it, see [Releasing](../README.md#releasing), and raise the pin.

## See also

- [color](../color/README.md) — the color library `util` builds on
- [Gradle plugin](../xali-gradle/README.md) — how `api(...)` libraries are loaded
- [Root README](../README.md#releasing) — publishing and pins

## External resources

- [Paper scheduling](https://docs.papermc.io/paper/dev/scheduler/) — the schedulers the helpers wrap
- [kaml](https://github.com/charleskorn/kaml) — the YAML library behind `YamlFile`
