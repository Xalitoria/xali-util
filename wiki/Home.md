# XaliUtil

**XaliUtil** (`xali-util`) is a toolbox of eight small libraries for Paper, Folia, and Velocity plugins. Instead of writing color parsers, YAML loaders, Folia schedulers, and database setup from scratch in every plugin, you can drop in just the pieces you need.

Each library is published on its own to `https://maven.xali.host/releases` from [Xalitoria/xali-util](https://github.com/Xalitoria/xali-util). Because the pieces are split up, Velocity proxy plugins and shared code never accidentally pull in Bukkit or Paper classes.

## Choosing a Library

Start by picking **one** main platform library. Then add optional extras (like SQL databases, Redis, or signed proxy messages) only if your plugin needs them.

| Target | Artifact | What You Get |
|---|---|---|
| Paper or Folia plugin | `com.xalitoria.util:paper:0.14.0` | Folia-safe schedulers, Brigadier command helpers (`suggestMatching`, `suggestLastToken`, `withAndWithoutX`), vanish checks, built-in placeholders, plus `common`, `strings`, and `color`. |
| Velocity 4 proxy plugin | `com.xalitoria.util:velocity:0.14.0` | Velocity Brigadier helpers, schedulers, SLF4J messaging, `forwardingSecret`, plus `common`, `strings`, and `color`. |
| Shared module (no platform API) | `com.xalitoria.util:common:0.14.0` | Adventure messaging, `YamlFile`, `OfflineCache`, `PeriodClock`, `DatabaseConfig`, `ForwardingSecret`, plus `strings` and `color`. |
| Strings and safe placeholders only (Java 11+, no Adventure) | `com.xalitoria.util:strings:0.2.0` | Compile-time English constants (`Heading`, `CommandMessages`, `PeriodLabels`, `ValidationMessages`, `TimeUnitLabels`), `SafeFiller`, `LocalizedPlaceholders`, `TimeWords`, `Pager`, `PageMeta`, `verbatim`, and `color`. |
| Colors and gradients only (Java 8+, no Adventure) | `com.xalitoria.util:color:0.4.0` | Legacy `&`/`§` codes, hex, named colors, CMI gradients, Mixbox pigment blending, MiniMessage conversion, and ANSI terminal colors. |
| SQLite / MariaDB / MySQL / PostgreSQL storage | `com.xalitoria.util:database:0.3.0` | HikariCP connection pools + Exposed database setup (`Databases.openPool`, `connect`, `migrate`, `inTransaction`) and JDBC drivers. |
| Signed Paper ↔ Velocity messages | `com.xalitoria.util:link:0.2.0` | JDK-only HMAC-SHA256 signed plugin messages (`SignedFrames`) with v2 replay protection and channel binding. |
| Multi-server Redis sync | `com.xalitoria.util:redis:0.1.3` | Auto-reconnecting Jedis pub/sub (`RedisLink`) and last-write-wins hashes (`VersionedHash`). |

## Module Matrix

| Artifact | Coordinates | Version | Target JVM | Root Package | Purpose |
|---|---|---|---|---|---|
| `color` | `com.xalitoria.util:color` | `0.4.0` | Java 8 | `com.xalitoria.util.color` | Adventure-free legacy `&`/`§` codes, hex, Bukkit hex, named colors, CMI gradients, Mixbox blending, MiniMessage conversion, and ANSI output. |
| `strings` | `com.xalitoria.util:strings` | `0.2.0` | Java 11 | `com.xalitoria.util.strings` | Builds on `color`. Adventure-free English constants (`Heading`, `CommandMessages`, `PeriodLabels`, `ValidationMessages`, `TimeUnitLabels`), `LocalizedPlaceholders`, `SafeFiller`, `TimeWords`, `Pager`, `PageMeta`, `Placeholderable`, `formatArgs`, and `verbatim`/`escape*`. |
| `common` | `com.xalitoria.util:common` | `0.14.0` | Java 11 | `com.xalitoria.util` | Builds on `strings`. Adventure messaging (`Audience`, `Logger`, `toComponent`), `YamlFile`, `ConfigErrors`, `DatabaseConfig`, `OfflineCache`, `ForwardingSecret`, `Period`/`PeriodClock`, `parseDuration`, `ticks`, and serializers (`BigDecimal`, `UUID`, `BlockPos`, `State`, `Recipient`, `StringList`). |
| `paper` | `com.xalitoria.util:paper` | `0.14.0` | Java 11 | `com.xalitoria.util.paper` | Builds on `common`. Folia-safe schedulers, Brigadier helpers, permissions, vanish visibility, player/world/time placeholders, `Location`/`Vector`/`BlockPos` serializers, and Bukkit `Recipient` helpers. |
| `velocity` | `com.xalitoria.util:velocity` | `0.14.0` | Java 17 | `com.xalitoria.util.velocity` | Builds on `common`. Velocity Brigadier and permission helpers, schedulers, coroutine scopes, SLF4J messaging and config errors, `forwardingSecret`, and Velocity `Recipient` helpers. |
| `link` | `com.xalitoria.util:link` | `0.2.0` | Java 11 | `com.xalitoria.util.link` | JDK-only HMAC-SHA256 signed plugin-channel messages (`SignedFrames`) with version, clock-skew, optional v2 nonce replay, and size checks. |
| `database` | `com.xalitoria.util:database` | `0.3.0` | Java 17 | `com.xalitoria.util.database` | Builds on `common`. Shared HikariCP + Exposed setup (`Databases.openPool`, `connect`, `migrate`, `Database.inTransaction`) with SQLite, MariaDB, MySQL, and PostgreSQL drivers. |
| `redis` | `com.xalitoria.util:redis` | `0.1.3` | Java 17 | `com.xalitoria.util.redis` | Standalone Jedis wrapper (`RedisConfig`, `RedisLink`, `VersionedHash`) with auto-reconnecting pub/sub and last-write-wins hashes. |

> [!NOTE]
> Each library targets the oldest Java version it can (Java 8, 11, or 17) so more projects can use it. However, running tests for `common`, `paper`, and `velocity` needs Java 25 because Paper 26.x and Adventure 5.x require it. See the full Java version table in [Troubleshooting](Troubleshooting#jvm-targets-and-unsupportedclassversionerror).

## Quick Start

1. Add the Xali Maven repository and your platform library to Gradle.

   **File:** `build.gradle.kts`
   ```kotlin
   repositories {
       maven("https://maven.xali.host/releases") {
           content {
               includeGroup("com.xalitoria.util")
           }
       }
       mavenCentral()
   }

   dependencies {
       api("com.xalitoria.util:paper:0.14.0")     // Paper / Folia (pulls in common, strings, and color)
       api("com.xalitoria.util:database:0.3.0")   // Optional SQL helper
       api("com.xalitoria.util:link:0.2.0")       // Optional signed proxy messages
   }
   ```

2. Load a YAML config, fill a player-safe message, and send it on the player's owning thread (the Folia region thread that controls that player).

   ```kotlin
   import com.xalitoria.util.config.YamlFile
   import com.xalitoria.util.message.pass
   import com.xalitoria.util.paper.runTask
   import com.xalitoria.util.strings.SafeFiller
   import com.xalitoria.util.strings.localeOf

   val config = YamlFile(dataPath.resolve("config.yml"), PluginConfig.serializer(), ::PluginConfig)
   config.load()                                                                    // writes config.yml if missing
   val filler = SafeFiller(localeOf(config.data.language))
   val welcome = filler.fill("Welcome back, {player}!", "player" to player.name)    // "Welcome back, Steve!"
   player.runTask(plugin) { player.pass(welcome) }                                  // green text on player's thread
   ```

## Documentation

| Page | What It Covers |
|---|---|
| [Installation](Installation) | Gradle and Maven setup, artifact names, catalog aliases, runtime loading (`api` vs. shading), and publishing order. |
| [Messages and Colors](Messages-and-Colors) | `Audience` and `Logger` messaging, `LocalizedPlaceholders`, `SafeFiller`, `Pager`, injection safety, and `color`. |
| [Config and Data](Config-and-Data) | `YamlFile`, `ConfigErrors`, `parseDuration`, `ticks`, `DatabaseConfig` + `util:database`, `util:redis`, `OfflineCache`, and `PeriodClock`. |
| [Platform and Scheduling](Platform-and-Scheduling) | Folia-safe Paper schedulers, Brigadier helpers, vanish visibility, placeholders, `BlockPos`, Velocity helpers, and `util:link` + `ForwardingSecret`. |
| [Public API](Public-API) | Copy-and-paste Kotlin recipes for all eight libraries, plus Java examples for key shared APIs. |
| [Troubleshooting](Troubleshooting) | Common errors, why they happen, and how to fix them with Bad vs. Good examples. |

## See Also

- [Repository README](https://github.com/Xalitoria/xali-util/blob/main/README.md) — module layout and contributor notes.
- [Color README](https://github.com/Xalitoria/xali-util/blob/main/color/README.md) — full color syntax guide and golden test workflow.

## External Resources

- **GitHub**: [Xalitoria/xali-util](https://github.com/Xalitoria/xali-util) ([Issues](https://github.com/Xalitoria/xali-util/issues), [License (MPL-2.0)](https://github.com/Xalitoria/xali-util/blob/main/LICENSE))
- **Maven Repository**: [maven.xali.host/releases](https://maven.xali.host/releases) (`com.xalitoria.util:*`)
- **Documentation**: [PaperMC Docs](https://docs.papermc.io/paper/), [Folia Docs](https://docs.papermc.io/folia/), [Velocity Docs](https://docs.papermc.io/velocity/), [Adventure Docs](https://docs.advntr.dev/), [JetBrains Exposed](https://www.jetbrains.com/help/exposed/), [kaml](https://github.com/charleskorn/kaml)
