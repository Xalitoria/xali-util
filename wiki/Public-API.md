# XaliUtil Public API

## Named placeholders (`LocalizedPlaceholders` & `SafeFiller`)

```kotlin
val text = LocalizedPlaceholders(locale, words)
    .with("player", name)
    .with("time", seconds)
    .fill("{player} played {time|duration}")
```

Pass untrusted values through `SafeFiller.fill(...)` (which escapes them with `verbatim()`) and pre-formatted admin text through `SafeFiller.fillExcept(...)`.

## Database configuration & bootstrap (`util/common` + `util/database`)

```kotlin
val database = DatabaseConfig(
    tablePrefix = "xalirefer_",
    sqlite = DatabaseConfig.Sqlite("xalirefer.db"),
    mysql = DatabaseConfig.Mysql(database = "refer"),
)

val source = Databases.openPool("XaliRefer-DB", plugin.dataFolder, database)
val db = Databases.connect(source)
Databases.migrate(db, AccountTable, ReferralTable)
```

## Signed proxy-server frames (`util/link`)

```kotlin
val frames = SignedFrames()
val packet = frames.seal(secretBytes, payloadBytes)
val verified = frames.open(secretBytes, packet) // null if tampered, expired, or wrong version
```

## Folia-safe scheduling (`util/paper`)

```kotlin
player.runTask(plugin) { player.sendMessage(component) }
location.runTask(plugin) { location.block.type = Material.AIR }
plugin.runTaskAsynchronously { saveToDatabase() }
```

## Redis pub/sub & versioned state (`util/redis`)

```kotlin
val link = RedisLink(config.redis, listOf("myplugin:sync"), "MyPlugin-Redis", log, listener)
link.start()
link.publish("myplugin:sync", message)
```
