# Platform and Scheduling

This page shows how to run Folia-safe tasks, register commands, look up players, and send tamper-proof messages between Paper and Velocity. The Paper helpers live in `util:paper`, the proxy helpers live in `util:velocity`, and signed messaging lives in `util:link`.

## Paper and Folia Scheduling (`com.xalitoria.util.paper`)

On classic Paper, the whole world runs on one main thread. On **Folia**, different parts of the world run in parallel on separate **region threads**, so Bukkit's old `server.scheduler` is gone and touching a player or block from the wrong thread crashes.

The helpers in `com.xalitoria.util.paper` automatically pick the right Paper or Folia scheduler so one codebase works smoothly on both servers.

### Picking the Right Scheduler

| What You Touch | Helper | Owning Thread |
|---|---|---|
| One player or entity | `entity.runTask(plugin) {}`, `entity.runTaskLater(plugin, delay) {}`, `entity.runTaskTimer(plugin, delay, period) {}` | The entity's region thread. Returns `ScheduledTask?` (`null` if the entity is **retired** — removed from the world or logged out). |
| World state at a location (blocks, chunks, spawning) | `location.runTask(plugin) {}`, `location.runTaskLater(plugin, delay) {}`, `location.runTaskTimer(plugin, delay, period) {}` | The region thread owning that chunk. |
| A `CommandSender` (player or console) | `sender.runOwned(plugin) {}`, `sender.runOwnedLater(plugin, ticks) {}` | The player's region thread if `sender is Entity`, or the global region for console. Returns `Unit` (no `TaskContext` receiver). |
| Neither players nor blocks (console commands, global state) | `plugin.runTask {}`, `plugin.runTaskLater(delay) {}`, `plugin.runTaskTimer(delay, period) {}` | Global region on Folia (main thread on Paper). Owns **no** players or blocks on Folia. |
| Off-thread work (DB, HTTP, file I/O) | `plugin.runTaskAsynchronously {}`, `plugin.runTaskLaterAsynchronously(delay) {}`, `plugin.runTaskTimerAsynchronously(delay, period) {}` | Async worker thread. Must not touch world or player state. |
| Global region from a coroutine | `plugin.onGlobalThread { ... }` | Suspends until the global region runs the block and returns its result (or rethrows). No `TaskContext` receiver. |

```kotlin
import com.xalitoria.util.paper.coroutineScope
import com.xalitoria.util.paper.onGlobalThread
import com.xalitoria.util.paper.runConsoleCommand
import com.xalitoria.util.paper.runOwned
import com.xalitoria.util.paper.runTaskAsynchronously
import com.xalitoria.util.paper.runTaskTimer

// Plugin-owned coroutine scope (SupervisorJob + Dispatchers.Default + logged exceptions)
val scope = plugin.coroutineScope() // cancel in onDisable()

// Inside runTask* blocks, `this` is TaskContext (`cancel()`, `isCancelled`, `task`).
// (`runOwned`, `runOwnedLater`, and `onGlobalThread` take a plain lambda with no TaskContext receiver.)
player.runTaskTimer(plugin, delay = 20L, period = 20L) {
    if (!player.isOnline) {
        cancel()
        return@runTaskTimer
    }
    player.sendActionBar(component)
}

// Run a console command from any thread (leading '/' is stripped):
plugin.runConsoleCommand("say Server backup complete")

// Do slow work off-thread, then hop back to the sender's owning thread:
plugin.runTaskAsynchronously {
    val report = loadReport()
    sender.runOwned(plugin) {
        sender.sendMessage(report)
    }
}
```

> [!NOTE]
> All delays and repeat timers use Minecraft ticks (`20` ticks = `1` second, so `1` tick = `50 ms`). Async helpers automatically convert ticks to milliseconds. Tick-based schedulers bump `0` up to `1` tick because Folia rejects `0`, while `runTaskLaterAsynchronously(delay <= 0)` runs immediately.

## Paper Brigadier, Permissions, and Player Visibility

### Brigadier Helpers

Paper uses Mojang's **Brigadier** command tree for tab-completion and argument parsing. `util:paper` includes small helpers to keep command registration clean:

```kotlin
import com.mojang.brigadier.arguments.StringArgumentType
import com.xalitoria.util.paper.CommandResult
import com.xalitoria.util.paper.getPlayer
import com.xalitoria.util.paper.nextArg
import com.xalitoria.util.paper.orElse
import com.xalitoria.util.paper.register
import com.xalitoria.util.paper.suggestLastToken
import com.xalitoria.util.paper.suggestMatching
import com.xalitoria.util.paper.visiblePlayerNames
import com.xalitoria.util.paper.withAndWithoutX
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.command.brigadier.argument.ArgumentTypes

val node = Commands.literal("xaliexample")
    .nextArg {
        Commands.argument("target", ArgumentTypes.player())
            .suggests { ctx, builder ->
                builder.suggestMatching(plugin.server.visiblePlayerNames(ctx.source.sender))
            }
            .nextArg {
                Commands.argument("filters", StringArgumentType.greedyString())
                    .suggests { _, builder ->
                        builder.suggestLastToken { prior ->
                            listOf("day", "week", "month", "all").filterNot { it in prior }
                        }
                    }
                    .orElse { ctx ->
                        val target = ctx.getPlayer("target") ?: return@orElse CommandResult.FAIL()
                        ctx.source.sender.sendMessage(target.name)
                        CommandResult.PASS()
                    }
            }
    }
    .build()

// Expands ["example", "ex", "e"] -> ["example", "xexample", "ex", "xex", "e"] (1-letter aliases stay bare)
val aliases = withAndWithoutX(listOf("example", "ex", "e"))

// Logs a warning naming any alias already claimed by another plugin:
commands.register(plugin, node, "Example command", aliases)
```

- `CommandResult.PASS()` returns `1` (`Command.SINGLE_SUCCESS`); `CommandResult.FAIL()` returns `0`.
- `nextArg { ... }` and `orElse { ... }` shorten Brigadier tree setup.
- `SuggestionsBuilder.suggestMatching(names)` filters suggestions with `stringFilter` (prefix match for 1 letter, substring match for 2+ letters).
- `SuggestionsBuilder.suggestLastToken { prior -> ... }` suggests only the last space-separated word inside a `greedyString` argument. It shifts the offset so tab-completing replaces just the word being typed, while passing earlier words in `prior`.
- `withAndWithoutX(names)` expands aliases into both bare and `x`-prefixed forms (`"example"` → `["example", "xexample"]`). Single-letter aliases like `"r"` or `"f"` stay bare.
- `Commands.register(plugin, node, description, aliases)` logs a warning if another plugin already owns any command name or alias.

### Permission Helpers

- `Permissible.hasPermission(permission: String?)` — returns `true` when `permission` is `null` or empty.
- `Permissible.hasPermission(vararg permission: String)` — joins parts with `.`.
- `Permissible.hasAnyPermission(...)` — accepts `vararg String`, `List<String>`, `(prefix, suffixes)`, or `(prefix, aliases, suffix)`.

> [!WARNING]
> **Watch out for non-null `String` arguments on `hasPermission(...)`!**
> In Kotlin, a class's built-in member method always beats an extension function. Passing a plain `String` (like `""`) calls Bukkit's built-in `hasPermission(String)` instead of XaliUtil's optional-permission helper. XaliUtil's extension only runs when the argument has a nullable `String?` type.
>
> ```kotlin
> // Bad: "" is a non-null String, so Kotlin calls Bukkit's built-in hasPermission("") -> false
> val allowed = sender.hasPermission("")
>
> // Good: nullable String? calls XaliUtil's extension -> true for null or empty
> val optionalPerm: String? = config.requiredPermission // may be null or ""
> val allowed = sender.hasPermission(optionalPerm)
> ```

### Player Lookup and Vanish-Aware Visibility

| Helper | What It Does |
|---|---|
| `Server.findOnlinePlayer(input)` | Finds an online player by UUID or exact username. |
| `Server.findKnownPlayer(input)` | Finds an online or previously seen `OfflinePlayer` by UUID or cached name. Never contacts Mojang. |
| `Player.isVanished()` | Checks `"vanished"` Bukkit metadata (`true` for SuperVanish, PremiumVanish, Essentials, CMI, and similar plugins). |
| `CommandSender?.seesVanished()` | Checks `pv.see`, `sv.see`, `pv.see.level1..100`, `sv.see.level1..100`, `essentials.vanish.see`, and `cmi.seevanished`. Always `true` for console (`null` or non-`Player`). |
| `Player.isVisibleTo(viewer)` | Always `true` for console and self. Otherwise requires `viewer.canSee(target)` and, if vanished, `VanishAPI.canSee(viewer, target)` (when SuperVanish/PremiumVanish is loaded) or `viewer.seesVanished()`. |
| `Server.visiblePlayers(viewer)` / `visiblePlayerNames(viewer)` | Filters `onlinePlayers` through `isVisibleTo(viewer)`. |
| `OfflinePlayer.nameOrId` | Cached username, or `uniqueId.toString()` if unknown. |

Type aliases (`typealias` — alternate names for existing types that make code easier to read) `SenderPlayer`, `TargetPlayer`, `SenderId`, and `TargetId` help keep two-player function signatures clear.

## Built-In Paper Placeholders (`com.xalitoria.util.paper.placeholder`)

```kotlin
import com.xalitoria.util.paper.placeholder.placeholderable

val status = player.placeholderable.setPlaceholders("{player_name} in {player_world} ({player_ping}ms)")
// "Steve in world (24ms)"
```

- **`Player.placeholderable`** (`{player_<name>}`) and **`OfflinePlayer.placeholderable`**: Lazy expansion matching PlaceholderAPI's Player names (`name`, `display_name`, `uuid`, `uuid_dashed`, `world`, `x`/`y`/`z`, `direction`, `biome`, `health`, `level`, `item_in_hand_name`, `ping`, `colored_ping`, `has_permission_<node>`, `has_potioneffect_<effect>`, `location_*`, and more). Always call on the player's owning thread.
  - Item names (`item_in_hand_name`, `armor_<slot>_name`), `display_name`, `list_name`, and `custom_name` keep colors while escaping `<` (`escapeTagOpenings()`), so anvil-renamed items cannot inject MiniMessage tags.
  - Small differences from PlaceholderAPI (kept for consistency):
    - `uuid` has no dashes (`uuid_dashed` includes dashes) and `locale` uses `-` (`en-US`).
    - `absorption` is decimal (`0.0`) and `total_exp` returns current total XP points.
    - `colored_ping` uses `§a`/`§e`/`§c` at `50`/`100` ms, and `*_date` uses `MM/dd/yy HH:mm:ss`.
- **`PlayerPlaceholder`**: Hook point with `@Volatile var parser` and `@Volatile var relParser`, called via `PlayerPlaceholder.set(player, text)` and `PlayerPlaceholder.setRelational(sender, target, text)`. Plugins can plug PlaceholderAPI in here when installed.
- **`World.placeholderable`** (`{world_*}`): `name`, `key`, `player_count`, `entity_count`, `chunk_count`, `uuid`, `uuid_flat`, `seed`, `difficulty`, `sea_level`, `view_distance`, `simulation_distance`, `is_hardcore`, `is_day`, `is_night`, `is_raining`, `is_thundering`, `time`, `full_time`, `game_rule_<rule>`, and `game_time_*`.
- **`Long.placeholderable`** (`{time_*}`): Formats a millisecond duration or timestamp as `years`, `months`, `weeks`, `days`, `hours`, `minutes`, `seconds`, `ticks`, `milliseconds`, `duration_<unit>`, or `duration_<DateTimeFormatter pattern>`.

## Locations, Vectors, and Block Positions (`com.xalitoria.util.paper.serial`)

### `Vector`, `Location`, and `LocationData`

- **`VectorSerializer`** and **`XVector`** (`@Serializable(with = VectorSerializer::class) Vector`): Serializes a Bukkit `Vector` as `{ x, y, z }` doubles.
  - `Vector.destructured` returns a detached copy `Vector(x, y, z)`.
  - `BlockVector.destructured` returns `Triple(blockX, blockY, blockZ)` for positional destructuring (`val [x, y, z] = vec.destructured`).
- **`LocationSerializer`** and **`XLocation`** (`@Serializable(with = LocationSerializer::class) Location`): Serializes world UUID (`world.uid`), position, and look direction. When deserializing, it accepts either a world UUID or a world name.
  - Helper extensions: `Location.position`, `Location.blockVector`, `Block.position`, `Block.blockVector`, `Entity.position`, `Entity.blockVector`, and `Location.xData`.
- **`LocationData`**: `@Serializable` holder storing `coordinates: DoubleArray` (6 values: position + direction), `world-id`, and `world-name`. Exposes `posX/Y/Z`, `rotX/Y/Z`, `yaw`, `pitch`, `position`, `rotation`, live `world` lookup, `location` conversion, and `{pos_x/y/z}` / `{rot_x/y/z}` + world `Placeholderable` support.

### Block Coordinates (`BlockPos`)

`BlockPos` (`com.xalitoria.util.serial.BlockPos`, in `util:common`) is a platform-independent `@Serializable data class(val x: Long, val y: Long, val z: Long)` with an `Int` constructor (`BlockPos(x, y, z)`). It works in shared `:common` modules without Bukkit or Paper:

- Properties: `chunkX`, `chunkZ`, `centerX`, `centerY`, `centerZ`, plus `BlockPos.ZERO`.
- Math helpers: `offset(dx, dy, dz)`, `+`, `-`, unary `-`, `manhattanDistance(other)`, `distanceSquared(other)`, and `BlockPos.of(x, y, z)` (floors doubles).

`util:paper` (`com.xalitoria.util.paper.serial`) adds direct conversions between `BlockPos` and Bukkit/Paper/JOML types:

- **To `BlockPos` (`.blockPos`)**: `Location`, `LocationData`, `Block`, `Entity`, `Vector` (`XVector`/`BlockVector`), Paper `Position`, `BlockFace`, and JOML `Vector3ic`.
- **From `BlockPos`**: `toLocation(world)`, `toCenterLocation(world)`, `toLocationData(world)`, `toCenterLocationData(world)`, `toVector()`, `toCenterVector()`, `toBlockVector()`, `toPaperPosition()`, `toJoml()`, `blockIn(world)`, and `offset(face, distance)`.

```kotlin
import com.xalitoria.util.paper.serial.blockIn
import com.xalitoria.util.paper.serial.blockPos
import com.xalitoria.util.paper.serial.offset
import com.xalitoria.util.paper.serial.toCenterLocation
import org.bukkit.block.BlockFace

val cratePos = clickedBlock.blockPos               // BlockPos(x, y, z)
val above = cratePos.offset(BlockFace.UP, 1)       // one block higher
val spawnPoint = above.toCenterLocation(world)     // center of that block (+0.5)
val block = cratePos.blockIn(world)                // live Bukkit Block
```

## Velocity Helpers (`util:velocity`)

`com.xalitoria.util:velocity` (Java 17) gives Velocity 4 plugins matching helpers without pulling in Bukkit or Paper:

| Package | API |
|---|---|
| `com.xalitoria.util.velocity` | `CommandResult` (`PASS`/`FAIL`), `nextArg`, `orElse`, `SuggestionsBuilder.suggestMatching`, `CommandManager.registerBrigadier(plugin, node, vararg aliases)` |
| `com.xalitoria.util.velocity` | `PermissionSubject.hasOptionalPermission`, `hasPermission(vararg)`, `hasAnyPermission(...)` |
| `com.xalitoria.util.velocity` | `ProxyServer.runTask(plugin) {}`, `runTaskLater(plugin, delay: Duration) {}`, `runTaskTimer(plugin, delay: Duration, period: Duration) {}` |
| `com.xalitoria.util.velocity` | `velocityCoroutineScope(logger)` (cancel on `ProxyShutdownEvent`), `ProxyServer.findOnlinePlayer(input)`, `forwardingSecret(dataDirectory)` |
| `com.xalitoria.util.velocity.message` | SLF4J `Logger`: `send`, `pass`, `sendInfo`, `sendWarn`, `fail`, `fail(message, throwable, vararg replace)` |
| `com.xalitoria.util.velocity.config` | SLF4J `Logger.logConfigError(...)` |
| `com.xalitoria.util.velocity.message` | Velocity `Player` extensions on `Recipient`: `toSender`, `toTarget`, `message` |

```kotlin
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.velocitypowered.api.command.CommandSource
import com.xalitoria.util.velocity.CommandResult
import com.xalitoria.util.velocity.hasOptionalPermission
import com.xalitoria.util.velocity.orElse
import com.xalitoria.util.velocity.registerBrigadier
import com.xalitoria.util.velocity.runTaskTimer
import com.xalitoria.util.velocity.velocityCoroutineScope
import kotlin.time.Duration.Companion.minutes

val scope = velocityCoroutineScope(logger) // cancel on ProxyShutdownEvent

val node = LiteralArgumentBuilder.literal<CommandSource>("xaliproxy")
    .requires { it.hasOptionalPermission("xaliproxy.admin") }
    .orElse { ctx ->
        ctx.source.sendMessage(component)
        CommandResult.PASS()
    }
    .build()

// If you use xali-gradle's VelocityLoader, pass its 4th `plugin` constructor parameter instead of `this`:
proxy.commandManager.registerBrigadier(this, node, "xproxy")
proxy.runTaskTimer(this, delay = 1.minutes, period = 5.minutes) { refreshProxyState() }
```

## Signed Plugin Messages (`util:link` and `ForwardingSecret`)

A modded Minecraft client can send fake packets on any plugin messaging channel. Without a signature check, a player could trick your backend server into thinking a message came from Velocity!

`com.xalitoria.util:link` (`com.xalitoria.util.link.SignedFrames`, Java 11, JDK-only) stops forged packets using **HMAC-SHA256** — a mathematical tamper-proof stamp made from Velocity's shared forwarding secret. If anyone changes even one byte without knowing the secret, the stamp no longer matches and the packet is dropped immediately.

### Wire Format

```text
# Version 1 (replayProtection = false, 41-byte overhead):
[ HMAC-SHA256 of the rest: 32 bytes ][ version=1: 1 byte ][ timestamp (epoch ms): 8 bytes ][ plugin body ]

# Version 2 (replayProtection = true, 49-byte overhead):
[ HMAC-SHA256: 32 bytes ][ version=2: 1 byte ][ timestamp (epoch ms): 8 bytes ][ random nonce: 8 bytes ][ plugin body ]
```

`SignedFrames(maxFrame = 1024, maxSkewMillis = 60_000L, domain = "", replayProtection = false)` checks every incoming packet:

- Rejects packets that are unsigned, altered, signed with another secret, or on the wrong frame version.
- Rejects packets whose clock time differs by more than `±maxSkewMillis`, whose body is empty, or whose total size exceeds `maxFrame` (Bukkit caps plugin messages at `32,766` bytes).
- Setting `domain` (usually your plugin channel name) and optional per-call `context` ties each signature to that channel, blocking cross-channel replays.
- Turning on `replayProtection = true` switches to v2 frames, adding an 8-byte **nonce** (random one-time number) and rejecting any replayed packet inside `maxSkewMillis`. The replay map is capped at `16,384` entries (`MAX_SEEN`) and evicts the oldest entries when full.
- Verification runs in **constant time** (taking the same time no matter where a mismatch occurs, so attackers cannot guess signatures by timing responses) and caches `Mac` objects per thread.

### Finding the Forwarding Secret (`com.xalitoria.util.proxy.ForwardingSecret`)

`ForwardingSecret` lives in `com.xalitoria.util.proxy` (`util:common`), with shortcuts on Paper and Velocity:

- **Paper**: `plugin.forwardingSecret()` (calls `ForwardingSecret.ofServer(serverFolder)`) reads `proxies.velocity.secret` from `config/paper-global.yml` when `proxies.velocity.enabled` is `true`, and returns `""` otherwise. Read it once at startup.
- **Velocity**: `forwardingSecret(dataDirectory)` (calls `ForwardingSecret.ofProxy(proxyFolder)`) checks `VELOCITY_FORWARDING_SECRET`, then `forwarding-secret-file` in `velocity.toml`, then `forwarding.secret`. Returns `null` when missing or blank.

### Server-to-Proxy Relay Pattern

The Velocity proxy does not need to decode or re-sign packets. It just checks `frames.isFrame(bytes)` (which verifies byte length only, not the signature or frame version) and forwards the bytes to the other backend servers:

```kotlin
// Shared protocol in your :common module (`com.xalitoria.util:link`)
import com.xalitoria.util.link.SignedFrames

object SyncCodec {
    private const val OP_RELOAD = 1
    private val frames = SignedFrames(
        maxFrame = 1024,
        domain = "myplugin:main",
        replayProtection = true,
    )

    fun isFrame(data: ByteArray): Boolean = frames.isFrame(data)

    fun sealReload(secret: String, origin: String): ByteArray =
        frames.sealWith(secret) {
            writeByte(OP_RELOAD)
            writeUTF(origin)
        }

    fun openReload(secret: String?, data: ByteArray): String? =
        frames.openWith(secret, data) {
            if (readUnsignedByte() != OP_RELOAD) return@openWith null
            readUTF() // e.g. "survival"
        }
}
```

You can also use the raw byte-array methods `frames.seal(secret, body)` and `frames.open(secret, frame)`. Always append new opcode numbers at the end so servers updating one by one stay compatible.

## See Also

- [Config and Data](Config-and-Data#redis-utilredis) — use `util:redis` when updates must reach servers with zero players online.
- [Troubleshooting](Troubleshooting#folia-thread-violations-and-scheduler-pitfalls) — Folia scheduling fixes and [SignedFrames troubleshooting](Troubleshooting#signedframesopen-or-openwith-always-returns-null).
