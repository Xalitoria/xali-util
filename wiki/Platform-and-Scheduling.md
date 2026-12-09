# Platform and Scheduling

Platform-specific helpers live in `util:paper` (`com.xalitoria.util.bukkit`, `com.xalitoria.util.serial`) and `util:velocity` (`com.xalitoria.util.velocity`, `com.xalitoria.util.message`, `com.xalitoria.util.config`), while cross-server authenticated plugin messaging lives in `com.xalitoria:link` paired with `ForwardingSecret`.

## Paper & Folia scheduling (`com.xalitoria.util.bukkit`)

The legacy Bukkit scheduler (`server.scheduler`) does not exist on Folia. All helpers in `com.xalitoria.util.bukkit` wrap Paper's global, region, entity, and async schedulers so the exact same code runs on both Paper and Folia.

### Picking the right scheduler

| What the code touches | Helper | Owning thread |
|---|---|---|
| One player or entity | `entity.runTask(plugin) {}`, `entity.runTaskLater(plugin, delay) {}`, `entity.runTaskTimer(plugin, delay, period) {}` | The entity's owning region thread. Returns `ScheduledTask?` (`null` if the entity is already retired). |
| World state at a location (blocks, chunks, spawning) | `location.runTask(plugin) {}`, `location.runTaskLater(plugin, delay) {}`, `location.runTaskTimer(plugin, delay, period) {}` | The region thread owning that chunk. |
| A `CommandSender` (player or console) | `sender.runOwned(plugin) {}`, `sender.runOwnedLater(plugin, ticks) {}` | The player's region thread if `sender is Entity`, otherwise the global region. |
| Neither players nor blocks (console commands, global plugin state) | `plugin.runTask {}`, `plugin.runTaskLater(delay) {}`, `plugin.runTaskTimer(delay, period) {}` | Global region on Folia (main thread on Paper). Owns **no** players or blocks on Folia. |
| Off-thread work (DB, HTTP, file I/O) | `plugin.runTaskAsynchronously {}`, `plugin.runTaskLaterAsynchronously(delay) {}`, `plugin.runTaskTimerAsynchronously(delay, period) {}` | Async worker thread. Must not touch world or player state. |
| Awaiting the global region in a coroutine | `plugin.onGlobalThread { ... }` | Suspends until the global region runs the block and returns its result (or rethrows). |

```kotlin
import com.xalitoria.util.bukkit.coroutineScope
import com.xalitoria.util.bukkit.onGlobalThread
import com.xalitoria.util.bukkit.runConsoleCommand
import com.xalitoria.util.bukkit.runOwned
import com.xalitoria.util.bukkit.runTask
import com.xalitoria.util.bukkit.runTaskAsynchronously
import com.xalitoria.util.bukkit.runTaskTimer

// Plugin-owned coroutine scope (SupervisorJob + Dispatchers.Default + logged exceptions)
val scope = plugin.coroutineScope() // cancel in onDisable()

// Inside any task block, `this` is TaskContext (`cancel()`, `isCancelled`, `task`):
player.runTaskTimer(plugin, delay = 20L, period = 20L) {
    if (!player.isOnline) {
        cancel()
        return@runTaskTimer
    }
    player.sendActionBar(component)
}

// Dispatching a console command safely from any thread (leading '/' is stripped):
plugin.runConsoleCommand("say Server backup complete")

// Returning to a sender's owning thread after async work:
plugin.runTaskAsynchronously {
    val result = loadReport()
    sender.runOwned(plugin) {
        sender.sendMessage(result)
    }
}
```

> [!NOTE]
> Delays and periods are in ticks (`1` tick = `50 ms` for async helpers). On tick-based schedulers, a delay or period of `0` is clamped to `1` tick because Folia rejects `0`. `runTaskLaterAsynchronously(delay <= 0)` runs immediately.

## Paper Brigadier, permissions, and player visibility (`com.xalitoria.util.bukkit`)

### Brigadier helpers

```kotlin
import com.mojang.brigadier.arguments.StringArgumentType
import com.xalitoria.util.bukkit.CommandResult
import com.xalitoria.util.bukkit.getPlayer
import com.xalitoria.util.bukkit.nextArg
import com.xalitoria.util.bukkit.orElse
import com.xalitoria.util.bukkit.register
import com.xalitoria.util.bukkit.suggestMatching
import com.xalitoria.util.bukkit.visiblePlayerNames
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.command.brigadier.argument.ArgumentTypes

val node = Commands.literal("xaliexample")
    .nextArg {
        Commands.argument("target", ArgumentTypes.player())
            .suggests { ctx, builder ->
                builder.suggestMatching(plugin.server.visiblePlayerNames(ctx.source.sender))
            }
            .orElse { ctx ->
                val target = ctx.getPlayer("target") ?: return@orElse CommandResult.FAIL()
                ctx.source.sender.sendMessage(target.name)
                CommandResult.PASS()
            }
    }
    .build()

// Logs a warning naming any alias already owned by another plugin:
commands.register(plugin, node, "Example command", listOf("example", "xexample"))
```

- `CommandResult.PASS()` returns `1` (`Command.SINGLE_SUCCESS`); `CommandResult.FAIL()` returns `0`.
- `nextArg { ... }` and `orElse { ... }` streamline Brigadier tree construction.
- `SuggestionsBuilder.suggestMatching(names)` filters candidates with `stringFilter` (case-insensitive prefix for 1 char, contains for 2+ chars).
- `Commands.register(plugin, node, description, aliases)` warns in the plugin log if another plugin already claimed a label.

### Permission helpers

- `Permissible.hasPermission(permission: String?)` — returns `true` when `permission` is `null` or empty.
- `Permissible.hasPermission(vararg permission: String)` — joins segments with `.`.
- `Permissible.hasAnyPermission(...)` — overloads for `vararg String`, `List<String>`, `(prefix, suffixes)`, and `(prefix, aliases, suffix)`.

### Player lookup and vanish-aware visibility

| Helper | Behavior |
|---|---|
| `Server.findOnlinePlayer(input)` | Matches online player by UUID or exact username. |
| `Server.findKnownPlayer(input)` | Matches online or previously seen `OfflinePlayer` by UUID or cached name — never contacts Mojang. |
| `Player.isVanished()` | Checks `"vanished"` Bukkit metadata (`true` for SuperVanish, PremiumVanish, Essentials, CMI, etc.). |
| `CommandSender?.seesVanished()` | Checks `pv.see`, `sv.see`, `pv.see.level1..100`, `sv.see.level1..100`, `essentials.vanish.see`, and `cmi.seevanished`. Always `true` for console (`null` or non-`Player`). |
| `Player.isVisibleTo(viewer)` | Always `true` for console and self; otherwise requires Bukkit `viewer.canSee(target)` and, if vanished, either `VanishAPI.canSee(viewer, target)` (when SuperVanish/PremiumVanish is loaded, invoked via `MethodHandle`) or `viewer.seesVanished()`. |
| `Server.visiblePlayers(viewer)` / `visiblePlayerNames(viewer)` | Filters `onlinePlayers` through `isVisibleTo(viewer)`. |
| `OfflinePlayer.nameOrId` | Cached username, falling back to `uniqueId.toString()`. |

Typealiases `SenderPlayer`, `TargetPlayer`, `SenderId`, and `TargetId` clarify relational signatures.

## Built-in Paper placeholders (`com.xalitoria.util.bukkit.placeholder`)

- **`Player.placeholderable`** (`{player_<name>}`) and **`OfflinePlayer.placeholderable`**: Lazy, zero-allocation-when-unused placeholder expansion matching PlaceholderAPI's Player expansion names (`name`, `display_name`, `uuid`, `uuid_dashed`, `world`, `x`/`y`/`z`, `direction`, `biome`, `health`, `level`, `item_in_hand_name`, `ping`, `colored_ping`, `has_permission_<node>`, `has_potioneffect_<effect>`, `location_*`, etc.). Call on the player's owning thread.
  - Item names (`item_in_hand_name`, `armor_<slot>_name`), `display_name`, `list_name`, and `custom_name` preserve colors while escaping `<` (`escapeTagOpenings()`) so anvil-renamed items cannot inject MiniMessage tags.
  - Known differences from PlaceholderAPI (retained for backward compatibility): `uuid` is un-dashed (`uuid_dashed` has dashes), `absorption` is decimal (`0.0`), `locale` uses `-` (`en-US`), `total_exp` returns current total XP points, `colored_ping` uses `§a`/`§e`/`§c` at `50`/`100` ms, and `*_date` uses `MM/dd/yy HH:mm:ss`.
- **`PlayerPlaceholder`**: Global hook point with `@Volatile var parser` and `@Volatile var relParser`, invoked via `PlayerPlaceholder.set(player, text)` and `PlayerPlaceholder.setRelational(sender, target, text)`. Plugins can swap these when PlaceholderAPI is present.
- **`World.placeholderable`** (`{world_*}`): `name`, `key`, `player_count`, `entity_count`, `chunk_count`, `uuid`, `uuid_flat`, `seed`, `difficulty`, `sea_level`, `view_distance`, `simulation_distance`, `is_hardcore`, `is_day`, `is_night`, `is_raining`, `is_thundering`, `time`, `full_time`, `game_rule_<rule>`, and `game_time_*`.
- **`Long.placeholderable`** (`{time_*}`): Formats a millisecond duration/timestamp as `years`, `months`, `weeks`, `days`, `hours`, `minutes`, `seconds`, `ticks`, `milliseconds`, `duration_<unit>`, or `duration_<DateTimeFormatter pattern>`.

## `Location` and `Vector` serialization (`com.xalitoria.util.serial`)

`util:paper` provides Kotlinx serializers and typealiases for Bukkit geometry:

- **`VectorSerializer`** & **`XVector`** (`@Serializable(with = VectorSerializer::class) Vector`) plus `Vector.destructured`.
- **`LocationSerializer`** & **`XLocation`** (`@Serializable(with = LocationSerializer::class) Location`) plus `Location.position` and `Location.xData`.
- **`LocationData`**: `@Serializable` holder storing `coordinates: DoubleArray`, `world-id`, and `world-name`, with `posX/Y/Z`, `rotX/Y/Z`, `yaw`, `pitch`, `position`, `rotation`, live `world` lookup, `location` conversion, and `{pos_x/y/z}` / `{rot_x/y/z}` + world `Placeholderable` support.

## Velocity helpers (`util:velocity`)

`com.xalitoria.util:velocity` (Java 17) mirrors the Paper ergonomics for Velocity 4 proxies without touching Bukkit APIs:

| Package | API |
|---|---|
| `com.xalitoria.util.velocity` | `CommandResult` (`PASS`/`FAIL`), `nextArg`, `orElse`, `SuggestionsBuilder.suggestMatching`, `CommandManager.registerBrigadier(plugin, node, vararg aliases)` |
| `com.xalitoria.util.velocity` | `PermissionSubject.hasOptionalPermission`, `hasPermission(vararg)`, `hasAnyPermission(...)` |
| `com.xalitoria.util.velocity` | `ProxyServer.runTask(plugin) {}`, `runTaskLater(plugin, delay: Duration) {}`, `runTaskTimer(plugin, delay: Duration, period: Duration) {}` |
| `com.xalitoria.util.velocity` | `velocityCoroutineScope(logger)` (cancel on `ProxyShutdownEvent`), `ProxyServer.findOnlinePlayer(input)`, `forwardingSecret(dataDirectory)` |
| `com.xalitoria.util.message` | SLF4J `Logger`: `send`, `pass`, `sendInfo`, `sendWarn`, `fail`, `fail(message, throwable, vararg replace)` |
| `com.xalitoria.util.config` | SLF4J `Logger.logConfigError(...)` |
| `com.xalitoria.util.serial.message` | Velocity `Player` extensions on `Recipient`: `toSender`, `toTarget`, `message` |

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

proxy.commandManager.registerBrigadier(this, node, "xproxy")
proxy.runTaskTimer(this, delay = 1.minutes, period = 5.minutes) { refreshProxyState() }
```

## Signed plugin messages (`util/link` and `ForwardingSecret`)

Any Minecraft client can forge packets on any plugin messaging channel. `com.xalitoria:link` (`com.xalitoria.util.link.SignedFrames`, Java 11, JDK-only) authenticates every server-proxy message with **HMAC-SHA256** using Velocity's forwarding secret.

### Wire format

```text
[ HMAC-SHA256 of the rest: 32 bytes ][ version: 1 byte ][ timestamp (epoch ms): 8 bytes ][ plugin body ]
```

- Total envelope overhead is **41 bytes** (`VERSION = 1`).
- `SignedFrames(maxFrame = 1024, maxSkewMillis = 60_000L)` rejects frames that are unsigned, modified anywhere, signed with another secret, on a different version, outside `±maxSkewMillis` of `now` (replay protection), empty-bodied, or larger than `maxFrame` (Bukkit caps plugin messages at 32,766 bytes).
- Verification uses constant-time digest comparison and caches `Mac` instances per thread.

### Finding the forwarding secret (`ForwardingSecret`)

- **On Paper**: `plugin.forwardingSecret()` (wrapping `ForwardingSecret.ofServer(serverFolder)`) reads `proxies.velocity.secret` from `config/paper-global.yml` when `proxies.velocity.enabled` is `true`, returning `""` otherwise. Read once at startup.
- **On Velocity**: `forwardingSecret(dataDirectory)` (wrapping `ForwardingSecret.ofProxy(proxyFolder)`) checks the `VELOCITY_FORWARDING_SECRET` environment variable first, then the file named by `forwarding-secret-file` in `velocity.toml`, falling back to `forwarding.secret`. Returns `null` when missing or blank.

### Server ↔ Proxy relay pattern

The proxy never needs to decode or re-sign frames — it only checks `frames.isFrame(bytes)` before relaying:

```kotlin
// Shared protocol in your :common module (`com.xalitoria:link`)
import com.xalitoria.util.link.SignedFrames

object SyncCodec {
    private const val OP_RELOAD = 1
    private val frames = SignedFrames(maxFrame = 1024)

    fun isFrame(data: ByteArray): Boolean = frames.isFrame(data)

    fun sealReload(secret: String, origin: String): ByteArray =
        frames.sealWith(secret) {
            writeByte(OP_RELOAD)
            writeUTF(origin)
        }

    fun openReload(secret: String?, data: ByteArray): String? =
        frames.openWith(secret, data) {
            if (readUnsignedByte() != OP_RELOAD) return@openWith null
            readUTF()
        }
}
```

Raw byte-array helpers `frames.seal(secret, body)` and `frames.open(secret, frame)` are also available when you already have serialized bytes. Keep body opcodes append-only to preserve wire compatibility across rolling upgrades.

## See also

- [Config and Data](Config-and-Data) — use `util/redis` instead of `util/link` when messages must reach empty servers.
- [Troubleshooting](Troubleshooting) — Folia thread violations and `SignedFrames` verification failures.
