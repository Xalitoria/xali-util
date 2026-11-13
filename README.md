# xali-util

**xali-util** is the library the Xali plugins share: Bukkit helpers, message sending and formatting, YAML configuration
files, kotlinx.serialization serializers for Bukkit and JDK types, and Brigadier command helpers. It is published as
`com.xalitoria:util` and targets Java 11.

## Installation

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

```console
user $ ./gradlew :util:publish
```

The artifact goes to `https://maven.xali.host/releases`. The credentials are read from the environment variables
`MAVEN_USER` and `MAVEN_TOKEN`, or the Gradle properties `maven.user` and `maven.token`.

## Usage

All packages are under `com.xalitoria.util`.

| Package | Holds |
|---|---|
| `bukkit` | Scheduler helpers that run on Paper and on Folia (see below), `Plugin.coroutineScope()` and `Plugin.runConsoleCommand()`, permission helpers (`Permissible.hasAnyPermission` and others), player lookup (`Server.findOnlinePlayer`, `findKnownPlayer`, `OfflinePlayer.nameOrId`), the `SenderPlayer` and `TargetPlayer` aliases, and the Brigadier helpers `nextArg`, `orElse`, `getPlayer`, `suggestMatching` and `Commands.register(plugin, ...)`, which warns about a command name that another plugin holds. |
| `bukkit.placeholder` | `PlayerPlaceholder` and the time and world placeholders. |
| `message` | `send`, `pass`, `info`, `warn` and `fail` for `CommandSender` and `Logger` (colored with `PASS_COLOR` and the others), `formatArgs` (`{0}`, `{1}`), `String.toComponent()`, `String.verbatim()` (text that shows as written when it is a message argument), `Pager` and `Placeholderable`. |
| `config` | `YamlFile<T>`: a YAML file read and written through kaml. Missing files are created from the defaults, unknown keys are ignored, and defaults are written out. |
| `config` (database) | `DatabaseConfig`: the `database` section of a plugin's configuration (type, table prefix, SQLite file, MariaDB/MySQL login), with `DatabaseType`, the `DatabaseSettings` interface for plugins that add settings of their own, and the JDBC URL and driver class of a server. It only holds settings; connecting is up to the plugin. |
| `serial` | Serializers for `BigDecimal`, `Location`, `Vector` and `UUID`, and `message` (`State`, `Recipient`, `StringList`) for configurable messages. |
| `kotlin` | Collection helpers such as `toggle` and `stringFilter`, and `parseDuration(key, text)`, which reads `30s`, `5m` or `1h 30m` from a configuration file and names the setting when it is wrong. |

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

Sources are under `util/kotlin` and tests under `util/test`; `./gradlew :util:test` runs them. They cover what needs no
server, such as the parsing, the filtering and the pager. `util` is a plain Java 11 library, so avoid APIs newer than Java
11 (its tests run on Java 25, which the Paper API needs). Every plugin uses the public helpers, so keep names and
signatures stable: the plugins see a change only after a release and a version bump.

## See also

- [color](../color/README.md) — the color library `util` builds on
- [Gradle plugin](../xali-gradle/README.md) — how `api(...)` libraries are loaded
