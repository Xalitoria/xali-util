# Public API Cookbook

Copy-and-paste Kotlin recipes for all eight **XaliUtil** libraries, plus Java examples for key shared APIs, with complete imports. Follow the link in each section for the full reference.

## 1. Strings, Safe Placeholders, and Message Models (`util:strings` and `util:common`)

Fill player-facing templates safely without letting players inject fake click commands or unwanted color codes. See [Messages and Colors](Messages-and-Colors#named-placeholders-localizedplaceholders-and-timewords).

### Kotlin

```kotlin
import com.xalitoria.util.message.pass
import com.xalitoria.util.serial.message.Recipient
import com.xalitoria.util.serial.message.State
import com.xalitoria.util.serial.message.StringList
import com.xalitoria.util.strings.CommandMessages
import com.xalitoria.util.strings.Heading
import com.xalitoria.util.strings.LocalizedPlaceholders
import com.xalitoria.util.strings.PageMeta
import com.xalitoria.util.strings.Pager
import com.xalitoria.util.strings.SafeFiller
import com.xalitoria.util.strings.TimeWords
import com.xalitoria.util.strings.localeOf

val locale = localeOf("en-us")
val words = TimeWords()

// Standard heading + shared English constants:
val helpTitle = "${Heading.of("EXAMPLE")} ${CommandMessages.HELP_TITLE}"
val reloadDone = CommandMessages.RELOAD_PASS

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

// Paged header with cleaned {command}:
val page = PageMeta.of(elements = totalCount, page = requestedPage, perPage = 10)
val header = filler.fillPage(messages.header, page, command = "xaliexample top")

// Serializable message models (State, Recipient, StringList):
val statusLabel = State(`true` = "on", `false` = "off").get(true) // "&aon"
val notify = Recipient(toSender = "&7Sent to &f{target}", toTarget = "&7Message from &f{sender}")
notify.send(senderAudience, targetAudience) {
    filler.fill(this, "sender" to senderName, "target" to targetName)
}

// StringList replaces both {index} and {line} with the 1-based item number (not the item's text).
// Items must implement Placeholderable (such as LocalizedPlaceholders) to fill per-item tokens.
val listTemplate = StringList(
    element = "&7{index}. &f{item}",
    header = "&eItems ({current_page}/{last_page})",
    footer = null, // defaults to "&m-----------------------------------------------------"
)
val itemPager = Pager(
    perPage = 5,
    currentPage = 1,
    LocalizedPlaceholders(locale).with("item", "Sword"),
    LocalizedPlaceholders(locale).with("item", "Shield"),
)
val renderedList = listTemplate.setPlaceholders(itemPager)
// "&eItems (1/1)\n&71. &fSword\n&72. &fShield\n"

audience.pass(safe)
```

### Java

```java
import com.xalitoria.util.strings.CommandMessages;
import com.xalitoria.util.strings.Heading;
import com.xalitoria.util.strings.PageMeta;
import com.xalitoria.util.strings.SafeFiller;
import com.xalitoria.util.strings.TextKt;
import com.xalitoria.util.strings.TimeWords;
import com.xalitoria.util.strings.TimeWordsKt;
import kotlin.Pair;

import java.util.Locale;
import java.util.Set;

// Compile-time English constants and headings:
String helpTitle = Heading.INSTANCE.of("EXAMPLE") + " " + CommandMessages.HELP_TITLE;
String noPerm = CommandMessages.NO_PERMISSION;

// SafeFiller escapes untrusted player strings automatically:
Locale locale = TimeWordsKt.localeOf("en-us");
SafeFiller filler = new SafeFiller(locale, new TimeWords());

String safe = filler.fill(
    "{player} earned {amount|number} {amount|plural:coin,coins}",
    new Pair<>("player", playerName),
    new Pair<>("amount", 500L)
);
// "Steve earned 500 coins"

// Keep admin-formatted values unescaped with fillExcept:
String withTag = filler.fillExcept(
    "{player} equipped {tag}",
    Set.of("tag"),
    new Pair<>("player", playerName),
    new Pair<>("tag", "{#a0a>}[VIP]{#fff<}")
);

// Paged header with cleaned {command}:
PageMeta page = PageMeta.Companion.of(totalCount, requestedPage, 10);
String header = filler.fillPage(headerTemplate, page, "xaliexample top");

// Direct escaping helper:
String safeText = TextKt.verbatim(untrustedInput);
```

## 2. Colors, Gradients, and Java Access (`util:color`)

See [Messages and Colors](Messages-and-Colors#color-library-comxalitoriautilcolor).

### Kotlin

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
val ansi = "&aOnline".codesToAnsi() // 24-bit ANSI foreground codes ending with a reset (\u001B[0m)
```

### Java

```java
// Java accesses Kotlin resolver singletons via .INSTANCE
import com.xalitoria.util.color.resolver.AllColorResolver;
import com.xalitoria.util.color.resolver.HexColorResolver;
import com.xalitoria.util.color.resolver.TemplateGradientResolver;

String mini = AllColorResolver.INSTANCE.component("&lBold &#00ff88green");
// "<b>Bold <!obf><!b><!st><!u><!i><color:#00FF88>green"

String legacy = HexColorResolver.INSTANCE.legacy("&#ff5555Alert");
// "§x§f§f§5§5§5§5Alert"

String plain = AllColorResolver.INSTANCE.strip(
    TemplateGradientResolver.INSTANCE.strip("{#a0a>}Xali{#fff<} &aOK")
);
// "Xali OK"
```

## 3. Configuration and Durations (`util:common`)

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

## 4. Database Bootstrap and Transactions (`util:common` and `util:database`)

Open a reusable HikariCP connection pool, connect Exposed (Kotlin's SQL library), create missing tables, and run async queries without blocking game threads. See [Config and Data](Config-and-Data#sql-databases-databaseconfig-and-utildatabase).

> [!IMPORTANT]
> `DatabaseConfig.checkPrefix(...)` only **validates and returns** your prefix string — it does **not** save it anywhere. Store the returned prefix in your own table holder (such as `Tables.prefix`) **before** referencing any Exposed `Table` object.

```kotlin
import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.database.Databases
import com.xalitoria.util.database.inTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

val settings = DatabaseConfig(
    tablePrefix = "xalirefer_",
    sqlite = DatabaseConfig.Sqlite("xalirefer.db"),
    remote = DatabaseConfig.Remote(database = "refer"),
)

// Validate AND store the prefix yourself BEFORE touching any Exposed Table object:
Tables.prefix = DatabaseConfig.checkPrefix(settings.tablePrefix)

val source = Databases.openPool("XaliRefer-DB", plugin.dataFolder, settings, minimumRemotePool = 2)
val db = Databases.connect(source, retry = Databases.Retry(attempts = 8, minDelayMillis = 5, maxDelayMillis = 60))
Databases.migrate(db, AccountTable, ReferralTable)

val rows: Long = db.inTransaction { ReferralTable.selectAll().count() } // runs on Dispatchers.IO
```

## 5. Signed Proxy-Server Frames (`util:link` and `ForwardingSecret`)

Stamp Paper ↔ Velocity plugin messages with an HMAC-SHA256 signature and replay protection so modded clients cannot spoof server traffic. See [Platform and Scheduling](Platform-and-Scheduling#signed-plugin-messages-utillink-and-forwardingsecret).

### Kotlin

```kotlin
import com.xalitoria.util.link.SignedFrames
import com.xalitoria.util.paper.forwardingSecret

val secret: String = plugin.forwardingSecret() // Paper; on Velocity use forwardingSecret(dataDirectory)
val frames = SignedFrames(
    maxFrame = 1024,
    domain = "myplugin:main",
    replayProtection = true,
)

// Raw byte array payload:
val packet: ByteArray = frames.seal(secret, payloadBytes)
val verified: ByteArray? = frames.open(secret, packet) // null if forged, replayed, expired, or wrong secret/domain

// Structured DataOutputStream / DataInputStream payload:
val reloadFrame = frames.sealWith(secret) { writeByte(1); writeUTF("survival") }
val origin: String? = frames.openWith(secret, reloadFrame) {
    if (readUnsignedByte() != 1) null else readUTF() // "survival"
}

// Velocity proxy relay (no decoding needed):
if (frames.isFrame(incomingBytes)) relayToOtherServers(incomingBytes)
```

### Java

```java
import com.xalitoria.util.link.SignedFrames;
import com.xalitoria.util.proxy.ForwardingSecret;
import kotlin.Unit;

import java.nio.charset.StandardCharsets;

// Read Velocity's forwarding secret (Paper server folder shown).
// On Velocity, ofProxy has no @JvmOverloads, so pass System::getenv as the second argument:
// ForwardingSecret.INSTANCE.ofProxy(proxyFolder, System::getenv)
String secret = ForwardingSecret.INSTANCE.ofServer(serverFolder, err -> {
    logger.warning(err.getMessage());
    return Unit.INSTANCE;
});
if (secret.isBlank()) return;

SignedFrames frames = new SignedFrames(1024, SignedFrames.DEFAULT_MAX_SKEW_MILLIS, "myplugin:main", true);

// Seal and verify raw bytes:
byte[] payload = "survival".getBytes(StandardCharsets.UTF_8);
byte[] packet = frames.seal(secret, payload);
byte[] verified = frames.open(secret, packet); // null if forged, replayed, expired, or wrong secret/domain

// Proxy relay check (no decoding needed):
if (frames.isFrame(packet)) {
    relayToOtherServers(packet);
}
```

## 6. Folia Scheduling, Brigadier, and Block Positions (`util:paper`)

See [Platform and Scheduling](Platform-and-Scheduling#paper-and-folia-scheduling-comxalitoriautilpaper).

```kotlin
import com.mojang.brigadier.arguments.StringArgumentType
import com.xalitoria.util.paper.CommandResult
import com.xalitoria.util.paper.coroutineScope
import com.xalitoria.util.paper.onGlobalThread
import com.xalitoria.util.paper.register
import com.xalitoria.util.paper.runOwned
import com.xalitoria.util.paper.runTask
import com.xalitoria.util.paper.runTaskAsynchronously
import com.xalitoria.util.paper.serial.blockPos
import com.xalitoria.util.paper.serial.offset
import com.xalitoria.util.paper.serial.toCenterLocation
import com.xalitoria.util.paper.serial.xData
import com.xalitoria.util.paper.suggestLastToken
import com.xalitoria.util.paper.withAndWithoutX
import io.papermc.paper.command.brigadier.Commands
import org.bukkit.Material
import org.bukkit.block.BlockFace

val scope = plugin.coroutineScope() // cancel in onDisable()

player.runTask(plugin) { player.sendMessage(component) }        // player's region thread
location.runTask(plugin) { location.block.type = Material.AIR } // chunk's region thread
plugin.runTaskAsynchronously {
    val result = loadFromDatabase()
    sender.runOwned(plugin) { sender.sendMessage(result) }      // player's thread or global region
}

// Inside a coroutine:
val onlineCount: Int = plugin.onGlobalThread { plugin.server.onlinePlayers.size }

// Brigadier trailing-word completion + alias expansion:
val cmd = Commands.literal("xaliexample")
    .then(
        Commands.argument("tags", StringArgumentType.greedyString())
            .suggests { _, builder ->
                builder.suggestLastToken { prior ->
                    listOf("vip", "mvp", "staff").filterNot { it in prior }
                }
            }
            .executes { CommandResult.PASS() }
    )
    .build()
commands.register(plugin, cmd, "Example command", withAndWithoutX(listOf("example", "e")))

// Serializable BlockPos and LocationData:
val blockPos = player.location.blockPos.offset(BlockFace.UP, 1)
val centerLoc = blockPos.toCenterLocation(player.world)
val savedLocation = centerLoc.xData // serializable LocationData with {pos_x/y/z} placeholders
```

## 7. Velocity Commands, Scheduling, and SLF4J (`util:velocity`)

See [Platform and Scheduling](Platform-and-Scheduling#velocity-helpers-utilvelocity).

```kotlin
import com.xalitoria.util.velocity.forwardingSecret
import com.xalitoria.util.velocity.message.sendInfo
import com.xalitoria.util.velocity.registerBrigadier
import com.xalitoria.util.velocity.runTaskLater
import com.xalitoria.util.velocity.velocityCoroutineScope
import kotlin.time.Duration.Companion.seconds

val scope = velocityCoroutineScope(logger) // cancel on ProxyShutdownEvent
val secret: String? = forwardingSecret(dataDirectory)

// If you use xali-gradle's VelocityLoader, pass its 4th `plugin` constructor parameter instead of `this`:
proxy.runTaskLater(this, 5.seconds) { logger.sendInfo("Proxy sync ready.") }
proxy.commandManager.registerBrigadier(this, commandNode, "xalias")
```

## 8. Redis Pub/Sub and Versioned State (`util:redis`)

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
        override fun connected() = pullAll() // Initial sync and writes wait until connected()
        override fun message(channel: String, message: String) = pullOne(message)
    },
)
link.start()

// Later (after connected() runs, e.g. on an admin edit):
val client = link.commands ?: return // null while connecting or offline
when (val result = shared.assign(client, key = "motd", age = 0L, value = motdText)) {
    is Assigned.Taken -> keepTimestamp(result.modified)
    is Assigned.Newer -> applyRemote(result.held)
}
```

## 9. Offline Cache and Leaderboard Windows (`util:common`)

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

## See Also

- [Installation](Installation) — Gradle and Maven coordinates, runtime loading, and publishing order.
- [Messages and Colors](Messages-and-Colors) — full reference for `util:strings`, `util:common` messaging, and `util:color`.
- [Config and Data](Config-and-Data) — `YamlFile`, `util:database`, `util:redis`, `OfflineCache`, and `PeriodClock`.
- [Platform and Scheduling](Platform-and-Scheduling) — Folia scheduling, Brigadier, Velocity helpers, and `util:link`.
- [Troubleshooting](Troubleshooting) — common errors and Bad vs. Good fixes.
