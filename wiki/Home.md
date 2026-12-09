# XaliUtil

**XaliUtil** (`xali-util`) is the shared library family used across the Xali Minecraft plugins. It is split into seven independently published artifacts so platform-agnostic `common` modules and Velocity proxies never pull Paper or Bukkit classes onto their classpath, and plugins take only the subsystems they need.

All seven artifacts are published to `https://maven.xali.host/releases` from the [Xalitoria/xali-util](https://github.com/Xalitoria/xali-util) repository.

## Module matrix

| Artifact | Coordinates | Version | Target JVM | Root Package | Purpose |
|---|---|---|---|---|---|
| `color` | `com.xalitoria:color` | `0.3.3` | Java 8 | `com.xalitoria.util.color` | Legacy `&`/`§` codes, hex, Bukkit hex, named colors, CMI gradients, Mixbox pigment mixing, MiniMessage conversion, and ANSI terminal output. |
| `common` | `com.xalitoria.util:common` | `0.12.0` | Java 11 | `com.xalitoria.util` | Platform-independent messaging (`Audience`, `Logger`, `LocalizedPlaceholders`, `SafeFiller`, `Pager`, `PageMeta`), `YamlFile`, `ConfigErrors`, `DatabaseConfig`, `OfflineCache`, `ForwardingSecret`, leaderboard `Period`/`PeriodClock`, `parseDuration`, `ticks`, and serializers (`BigDecimal`, `UUID`, `State`, `Recipient`, `StringList`). |
| `paper` | `com.xalitoria.util:paper` | `0.12.0` | Java 11 | `com.xalitoria.util` | Depends on `common`. Folia-safe Paper schedulers, Brigadier helpers, permissions, player/vanish visibility, player/world/time placeholders, `Location`/`Vector` serializers, and Bukkit relational `Recipient` extensions. |
| `velocity` | `com.xalitoria.util:velocity` | `0.12.0` | Java 17 | `com.xalitoria.util` | Depends on `common`. Velocity Brigadier/permission helpers, scheduler and coroutine scope helpers, SLF4J logger formatting and config-error logging, `forwardingSecret`, and Velocity `Player` `Recipient` extensions. |
| `link` | `com.xalitoria:link` | `0.1.2` | Java 11 | `com.xalitoria.util.link` | JDK-only HMAC-SHA256 signed plugin-channel frames (`SignedFrames`) with version, replay-window, and size validation. |
| `database` | `com.xalitoria:database` | `0.2.5` | Java 17 | `com.xalitoria.util.database` | Depends on `common`. Shared HikariCP + Exposed bootstrap (`Databases.openPool`, `connect`, `migrate`, `Database.inTransaction`) with SQLite, MariaDB, and MySQL drivers. |
| `redis` | `com.xalitoria:redis` | `0.1.2` | Java 17 | `com.xalitoria.util.redis` | Standalone Jedis wrapper (`RedisConfig`, `RedisLink`, `VersionedHash`) with auto-reconnecting pub/sub and Redis-clock last-write-wins hashes. |

> [!NOTE]
> `color`, `common`, `paper`, and `velocity` compile to Java 8, 11, or 17 bytecode for broad library compatibility, while their test suites run on Java 25 because Adventure 5.x and the Paper 26.x API require a modern JVM at runtime.

## Quick start

Add the Xali Maven repository and the artifact for your platform in Gradle (Kotlin DSL):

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
    // Paper / Folia plugin (re-exports common and color)
    api("com.xalitoria.util:paper:0.12.0")

    // Optional sibling libraries
    api("com.xalitoria:database:0.2.5")
    api("com.xalitoria:link:0.1.2")
}
```

Then use the helpers directly from Kotlin:

```kotlin
import com.xalitoria.util.bukkit.runTask
import com.xalitoria.util.config.YamlFile
import com.xalitoria.util.message.SafeFiller
import com.xalitoria.util.message.localeOf
import com.xalitoria.util.message.pass

val config = YamlFile(dataPath.resolve("config.yml"), PluginConfig.serializer(), ::PluginConfig)
config.load()

val filler = SafeFiller(localeOf(config.data.language))
player.runTask(plugin) {
    player.pass(filler.fill("Welcome back, {player}!", "player" to player.name))
}
```

## Wiki pages

- **[Installation](Installation)** — Gradle and Maven setup, all seven artifact coordinates, version catalog aliases, Paper/Velocity runtime `api(...)` loading vs. shading, and the publishing order.
- **[Messages and Colors](Messages-and-Colors)** — `Audience` and `Logger` messaging, `LocalizedPlaceholders`, `SafeFiller`, `Pager`/`PageMeta`, serializable message types (`State`, `Recipient`, `StringList`), MiniMessage injection defense, and the full `com.xalitoria.util.color` conversion and resolver API.
- **[Config and Data](Config-and-Data)** — `YamlFile<T>`, `ConfigErrors`, `parseDuration`, `ticks`, `DatabaseConfig` + `util/database` (HikariCP + Exposed), `util/redis` (`RedisLink`, `VersionedHash`), `OfflineCache`, and time-windowed leaderboards (`Period`, `PeriodClock`, `Snapshot`).
- **[Platform and Scheduling](Platform-and-Scheduling)** — Folia-safe Paper schedulers, Paper Brigadier/vanish/visibility/placeholders/`Location`/`Vector`, Velocity Brigadier/scheduler/SLF4J helpers, and HMAC-signed plugin messaging with `util/link` + `ForwardingSecret`.
- **[Public API](Public-API)** — Compact, copy-pasteable cookbook covering all seven modules with exact imports.
- **[Troubleshooting](Troubleshooting)** — Common pitfalls with JVM targets, SQLite foreign keys, MariaDB vs. MySQL drivers, MiniMessage/color injection, `applyColors(true)`, Folia threading, `YamlFile`, `SignedFrames`, and Redis.

## Repository documentation

- [Repository README](https://github.com/Xalitoria/xali-util/blob/main/README.md) — workspace overview, module details, and development notes.
- [Color README](https://github.com/Xalitoria/xali-util/blob/main/color/README.md) — color syntax reference and golden test workflow.
