# Public API Cookbook

Copy-pasteable recipes for all seven **XaliUtil** libraries, with exact imports and expected outputs. Follow each section link for full method tables.

## 1. Named and safe placeholders (`util:common`)

See [Messages and Colors](Messages-and-Colors#named-placeholders-localizedplaceholders-and-timewords).

```kotlin
import com.xalitoria.util.message.LocalizedPlaceholders
import com.xalitoria.util.message.PageMeta
import com.xalitoria.util.message.SafeFiller
import com.xalitoria.util.message.TimeWords
import com.xalitoria.util.message.localeOf
import com.xalitoria.util.message.pass

val locale = localeOf("en-us")
val words = TimeWords()

// Trusted values only:
val text = LocalizedPlaceholders(locale, words)
    .with("player", "Steve")
    .with("time", 3900L)
    .fill("{player} played {time|duration}")
// "Steve played 1 hour 5 minutes"

// Untrusted text (player names, reasons, item names):
val filler = SafeFiller(locale, words)
val safe = filler.fill(
    "{player} earned {amount|number} {amount|plural:coin,coins}",
    "player" to name,
    "amount" to 500L,
)
// "Steve earned 500 coins"

// Admin-authored formatted values kept intact via fillExcept:
val withTag = filler.fillExcept(
    "{player} equipped {tag}",
    rawKeys = setOf("tag"),
    "player" to name,
    "tag" to "{#a0a>}[VIP]{#fff<}",
)
// "Steve equipped {#a0a>}[VIP]{#fff<}"

// Paged header with sanitized {command}:
val page = PageMeta.of(elements = totalCount, page = requestedPage, perPage = 10)
val header = filler.fillPage(messages.header, page, command = "xaliexample top")

audience.pass(safe)
```

## 2. Colors, gradients, and Java access (`color`)

See [Messages and Colors](Messages-and-Colors#color-library-comxalitoriautilcolor).

```kotlin
import com.xalitoria.util.color.Color
import com.xalitoria.util.color.applyColors
import com.xalitoria.util.color.codesToAnsi
import com.xalitoria.util.color.componentColors
import com.xalitoria.util.color.gradient
import com.xalitoria.util.color.stripCmiGradients
import com.xalitoria.util.color.stripColors

val mini = "{#a0a>}&lXALI{#fff<} &7- &#00ff88Ready".componentColors()
// MiniMessage tags with Mixbox gradient and <!obf><!b><!st><!u><!i> resets

val legacy = "&aHello &#55ffffworld".applyColors()
// "§aHello §x§5§5§f§f§f§fworld"

val plain = "{#a0a>}Xali{#fff<} &cText".stripCmiGradients().stripColors()
// "Xali Text"

val grad = "Gradient".gradient(Color["#aa00aa"]!!, Color["#ffffff"]!!)
val ansi = "&aOnline".codesToAnsi()
```

```java
// Java resolver access via .INSTANCE
import com.xalitoria.util.color.resolver.AllColorResolver;
import com.xalitoria.util.color.resolver.HexColorResolver;

String mini = AllColorResolver.INSTANCE.component("&lBold &#00ff88green");
// "<b>Bold <!obf><!b><!st><!u><!i><color:#00FF88>green"

String legacy = HexColorResolver.INSTANCE.legacy("&#ff5555Alert");
// "§x§f§f§5§5§5§5Alert"
```

## 3. Configuration and durations (`util:common`)

See [Config and Data](Config-and-Data#yaml-configuration-yamlfile-and-configerrors).

```kotlin
import com.xalitoria.util.config.ConfigLoadException
import com.xalitoria.util.config.YamlFile
import com.xalitoria.util.config.logConfigError
import com.xalitoria.util.kotlin.parseDuration

val configFile = YamlFile(dataPath.resolve("config.yml"), MainConfig.serializer(), ::MainConfig)

// Startup (backs up broken configs to config.yml.bak):
configFile.loadOrBackup(
    validate = { cfg -> parseDuration("cooldown", cfg.cooldown) },
    onBackup = { bak, err -> logger.warning("Backed up broken config to ${bak.fileName}: ${err.message}") },
)

// Reload (strict — keeps previous configFile.data on error):
try {
    configFile.loadValidated { cfg -> parseDuration("cooldown", cfg.cooldown) }
} catch (e: ConfigLoadException) {
    logger.logConfigError(e, debug = debugMode)
}
```

## 4. Database bootstrap and transactions (`util:common` and `database`)

See [Config and Data](Config-and-Data#sql-databases-databaseconfig-and-utildatabase).

```kotlin
import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.database.Databases
import com.xalitoria.util.database.inTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

val settings = DatabaseConfig(
    tablePrefix = "xalirefer_",
    sqlite = DatabaseConfig.Sqlite("xalirefer.db"),
    mysql = DatabaseConfig.Mysql(database = "refer"),
)

DatabaseConfig.checkPrefix(settings.tablePrefix) // validate BEFORE touching any Exposed Table
val source = Databases.openPool("XaliRefer-DB", plugin.dataFolder, settings, minimumRemotePool = 2)
val db = Databases.connect(source, retry = Databases.Retry(attempts = 8, minDelayMillis = 5, maxDelayMillis = 60))
Databases.migrate(db, AccountTable, ReferralTable)

val rows: Long = db.inTransaction { ReferralTable.selectAll().count() } // Dispatchers.IO
```

## 5. Signed proxy-server frames (`link` and `ForwardingSecret`)

See [Platform and Scheduling](Platform-and-Scheduling#signed-plugin-messages-utillink-and-forwardingsecret).

```kotlin
import com.xalitoria.util.bukkit.forwardingSecret
import com.xalitoria.util.link.SignedFrames

val secret: String = plugin.forwardingSecret() // Paper; on Velocity use forwardingSecret(dataDirectory)
val frames = SignedFrames(maxFrame = 1024)

// Raw byte array payload:
val packet: ByteArray = frames.seal(secret, payloadBytes)
val verified: ByteArray? = frames.open(secret, packet) // null if forged, expired, or wrong secret/version

// Structured DataOutputStream / DataInputStream payload:
val reloadFrame = frames.sealWith(secret) { writeByte(1); writeUTF("survival") }
val origin: String? = frames.openWith(secret, reloadFrame) {
    if (readUnsignedByte() != 1) null else readUTF() // "survival"
}

// Velocity proxy relay (no decoding needed):
if (frames.isFrame(incomingBytes)) relayToOtherServers(incomingBytes)
```

## 6. Folia-safe scheduling and Brigadier (`util:paper`)

See [Platform and Scheduling](Platform-and-Scheduling#paper-and-folia-scheduling-comxalitoriautilbukkit).

```kotlin
import com.xalitoria.util.bukkit.coroutineScope
import com.xalitoria.util.bukkit.onGlobalThread
import com.xalitoria.util.bukkit.runOwned
import com.xalitoria.util.bukkit.runTask
import com.xalitoria.util.bukkit.runTaskAsynchronously
import org.bukkit.Material

val scope = plugin.coroutineScope() // cancel in onDisable()

player.runTask(plugin) { player.sendMessage(component) }        // player's region thread
location.runTask(plugin) { location.block.type = Material.AIR } // chunk's region thread
plugin.runTaskAsynchronously {
    val result = loadFromDatabase()
    sender.runOwned(plugin) { sender.sendMessage(result) }      // player's thread or global region
}

// Inside a coroutine:
val onlineCount: Int = plugin.onGlobalThread { plugin.server.onlinePlayers.size }
```

## 7. Velocity commands, scheduling, and SLF4J (`util:velocity`)

See [Platform and Scheduling](Platform-and-Scheduling#velocity-helpers-utilvelocity).

```kotlin
import com.xalitoria.util.message.sendInfo
import com.xalitoria.util.velocity.forwardingSecret
import com.xalitoria.util.velocity.registerBrigadier
import com.xalitoria.util.velocity.runTaskLater
import com.xalitoria.util.velocity.velocityCoroutineScope
import kotlin.time.Duration.Companion.seconds

val scope = velocityCoroutineScope(logger) // cancel on ProxyShutdownEvent
val secret: String? = forwardingSecret(dataDirectory)

proxy.runTaskLater(this, 5.seconds) { logger.sendInfo("Proxy sync ready.") }
proxy.commandManager.registerBrigadier(this, commandNode, "xalias")
```

## 8. Redis pub/sub and versioned state (`redis`)

See [Config and Data](Config-and-Data#redis-utilredis).

```kotlin
import com.xalitoria.util.redis.Assigned
import com.xalitoria.util.redis.RedisLink
import com.xalitoria.util.redis.VersionedHash

val shared = VersionedHash(
    hash = "${config.redis.prefix}:state",
    channel = "${config.redis.prefix}:state:changed",
)

val link = RedisLink(
    config = config.redis,
    channels = listOf(shared.channel),
    log = myRedisLog,
    threadName = "MyPlugin-Redis",
    whenDown = "changes stay local until Redis is back",
    listener = object : RedisLink.Listener {
        override fun connected() = pullAll()
        override fun message(channel: String, message: String) = pullOne(message)
    },
)
link.start()

val client = link.commands ?: return // null while connecting or offline
when (val result = shared.assign(client, key = "motd", age = 0L, value = motdText)) {
    is Assigned.Taken -> keepTimestamp(result.modified)
    is Assigned.Newer -> applyRemote(result.held)
}
```

## 9. Offline cache and leaderboard windows (`util:common`)

See [Config and Data](Config-and-Data#non-blocking-offline-cache-offlinecache).

```kotlin
import com.xalitoria.util.cache.OfflineCache
import com.xalitoria.util.time.Period
import com.xalitoria.util.time.PeriodClock
import com.xalitoria.util.time.Snapshot
import java.util.UUID

val cache = OfflineCache<UUID, Long>(
    scope = scope,
    maxAge = { 60_000L },
    failed = { id, err -> logger.warning("Cache load failed for $id: ${err.message}") },
    load = { id -> fetchCount(id) },
)
val cached: Long? = cache.get(player.uniqueId)?.value // non-blocking; null on first miss

val clock = PeriodClock.of(config.timeZone, config.weekStartsOn)
val window = clock.window(Period.WEEK)                // [from, until) in epoch ms
val board = Snapshot(window, topEntries).at()         // empty once window rolls over
```
