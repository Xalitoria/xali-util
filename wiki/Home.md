# XaliUtil

**XaliUtil** (`xali-util`) is a set of seven shared libraries for Paper, Folia, and Velocity plugins. Each artifact is published separately to `https://maven.xali.host/releases` from [Xalitoria/xali-util](https://github.com/Xalitoria/xali-util) so proxy plugins and platform-neutral modules never load Bukkit or Paper classes.

## Choosing a library

Add **one** platform artifact, plus optional siblings only where needed:

| Target | Artifact | Includes |
|---|---|---|
| Paper or Folia plugin | `com.xalitoria.util:paper:0.12.0` | Folia-safe schedulers, Brigadier, vanish visibility, built-in placeholders, `common`, `color`. |
| Velocity 4 proxy plugin | `com.xalitoria.util:velocity:0.12.0` | Velocity Brigadier, schedulers, SLF4J messaging, `forwardingSecret`, `common`, `color`. |
| Platform-neutral module | `com.xalitoria.util:common:0.12.0` | Messaging, `SafeFiller`, `YamlFile`, `OfflineCache`, `PeriodClock`, `DatabaseConfig`, `ForwardingSecret`, `color`. |
| Colors and gradients only (Java 8+) | `com.xalitoria:color:0.3.3` | Legacy `&`/`§`, hex, named colors, CMI gradients, Mixbox blending, MiniMessage conversion, ANSI output. |
| SQLite / MariaDB / MySQL storage | `com.xalitoria:database:0.2.5` | HikariCP + Exposed setup (`Databases.openPool`, `connect`, `migrate`, `inTransaction`) and JDBC drivers. |
| Signed Paper ↔ Velocity messages | `com.xalitoria:link:0.1.2` | JDK-only HMAC-SHA256 plugin-channel frames (`SignedFrames`) with replay protection. |
| Multi-server Redis sync | `com.xalitoria:redis:0.1.2` | Auto-reconnecting Jedis pub/sub (`RedisLink`) and Lua last-write-wins hashes (`VersionedHash`). |

## Module matrix

| Artifact | Coordinates | Version | Target JVM | Root Package | Purpose |
|---|---|---|---|---|---|
| `color` | `com.xalitoria:color` | `0.3.3` | Java 8 | `com.xalitoria.util.color` | Legacy `&`/`§` codes, hex, Bukkit hex, named colors, CMI gradients, Mixbox pigment mixing, MiniMessage conversion, and ANSI terminal output. |
| `common` | `com.xalitoria.util:common` | `0.12.0` | Java 11 | `com.xalitoria.util` | Messaging (`Audience`, `Logger`, `LocalizedPlaceholders`, `SafeFiller`, `Pager`, `PageMeta`), `YamlFile`, `ConfigErrors`, `DatabaseConfig`, `OfflineCache`, `ForwardingSecret`, leaderboard `Period`/`PeriodClock`, `parseDuration`, `ticks`, and serializers (`BigDecimal`, `UUID`, `State`, `Recipient`, `StringList`). |
| `paper` | `com.xalitoria.util:paper` | `0.12.0` | Java 11 | `com.xalitoria.util` | Depends on `common`. Folia-safe schedulers, Brigadier helpers, permissions, player/vanish visibility, player/world/time placeholders, `Location`/`Vector` serializers, and Bukkit relational `Recipient` extensions. |
| `velocity` | `com.xalitoria.util:velocity` | `0.12.0` | Java 17 | `com.xalitoria.util` | Depends on `common`. Velocity Brigadier/permission helpers, scheduler and coroutine scope helpers, SLF4J logger formatting and config-error logging, `forwardingSecret`, and Velocity `Player` `Recipient` extensions. |
| `link` | `com.xalitoria:link` | `0.1.2` | Java 11 | `com.xalitoria.util.link` | JDK-only HMAC-SHA256 signed plugin-channel frames (`SignedFrames`) with version, replay-window, and size validation. |
| `database` | `com.xalitoria:database` | `0.2.5` | Java 17 | `com.xalitoria.util.database` | Depends on `common`. Shared HikariCP + Exposed bootstrap (`Databases.openPool`, `connect`, `migrate`, `Database.inTransaction`) with SQLite, MariaDB, and MySQL drivers. |
| `redis` | `com.xalitoria:redis` | `0.1.2` | Java 17 | `com.xalitoria.util.redis` | Standalone Jedis wrapper (`RedisConfig`, `RedisLink`, `VersionedHash`) with auto-reconnecting pub/sub and Redis-clock last-write-wins hashes. |

> [!NOTE]
> `color`, `common`, `paper`, and `velocity` compile to Java 8, 11, or 17 bytecode. Their test suites run on Java 25 because Adventure 5.x and the Paper 26.x API require a newer JVM at runtime.

## Quick start

1. Add the Xali Maven repository and your platform dependency.

**File:** `build.gradle.kts`
```kotlin
repositories {
    maven("https://maven.xali.host/releases") {
        content {
            includeGroup("com.xalitoria")
            includeGroup("com.xalitoria.util")
        }
    }
    mavenCentral()
}

dependencies {
    api("com.xalitoria.util:paper:0.12.0")     // Paper / Folia (re-exports common and color)
    api("com.xalitoria:database:0.2.5")        // Optional SQL helper
    api("com.xalitoria:link:0.1.2")            // Optional signed proxy messages
}
```

2. Load a YAML config, format an injection-safe message, and send it on the player's owning thread.

```kotlin
import com.xalitoria.util.bukkit.runTask
import com.xalitoria.util.config.YamlFile
import com.xalitoria.util.message.SafeFiller
import com.xalitoria.util.message.localeOf
import com.xalitoria.util.message.pass

val config = YamlFile(dataPath.resolve("config.yml"), PluginConfig.serializer(), ::PluginConfig)
config.load()                                                                    // writes config.yml if missing
val filler = SafeFiller(localeOf(config.data.language))
val welcome = filler.fill("Welcome back, {player}!", "player" to player.name)    // "Welcome back, Steve!"
player.runTask(plugin) { player.pass(welcome) }                                  // green text on player's thread
```

## Documentation

| Page | Covers |
|---|---|
| [Installation](Installation) | Gradle and Maven setup, coordinates, catalog aliases, runtime loading (`api` vs. shading), and publishing order. |
| [Messages and Colors](Messages-and-Colors) | `Audience` and `Logger` messaging, `LocalizedPlaceholders`, `SafeFiller`, `Pager`, injection defense, and `color`. |
| [Config and Data](Config-and-Data) | `YamlFile`, `ConfigErrors`, `parseDuration`, `DatabaseConfig` + `util/database`, `util/redis`, `OfflineCache`, and `PeriodClock`. |
| [Platform and Scheduling](Platform-and-Scheduling) | Folia-safe Paper schedulers, Brigadier, vanish/placeholders, Velocity helpers, and `util/link` + `ForwardingSecret`. |
| [Public API](Public-API) | Copy-pasteable Kotlin and Java recipes for all seven libraries with exact imports. |
| [Troubleshooting](Troubleshooting) | Cause-and-fix entries with Bad vs. Good code snippets. |

## See also

- [Repository README](https://github.com/Xalitoria/xali-util/blob/main/README.md) — module layout and development notes.
- [Color README](https://github.com/Xalitoria/xali-util/blob/main/color/README.md) — color syntax reference and golden test workflow.

## External Resources

- **GitHub**: [Xalitoria/xali-util](https://github.com/Xalitoria/xali-util) ([Issues](https://github.com/Xalitoria/xali-util/issues), [License](https://github.com/Xalitoria/xali-util/blob/main/LICENSE))
- **Maven Repository**: [maven.xali.host/releases](https://maven.xali.host/releases) (`com.xalitoria.util:*`, `com.xalitoria:*`)
- **Documentation**: [PaperMC Docs](https://docs.papermc.io/paper/), [Folia Docs](https://docs.papermc.io/folia/), [Velocity Docs](https://docs.papermc.io/velocity/), [Adventure Docs](https://docs.advntr.dev/), [JetBrains Exposed](https://www.jetbrains.com/help/exposed/), [kaml](https://github.com/charleskorn/kaml)
