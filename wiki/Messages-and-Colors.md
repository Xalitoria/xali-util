# Messages and Colors

XaliUtil makes chat messages, placeholders, and colors easy and safe. It splits those tools across three small packages:

- **`com.xalitoria.util.strings`** (`com.xalitoria.util:strings`, Java 11, Adventure-free)
  - Holds built-in English message constants (`Heading`, `CommandMessages`, `PeriodLabels`, `ValidationMessages`, `TimeUnitLabels`).
  - Fills named placeholders (`LocalizedPlaceholders`, `TimeWords`, `localeOf`) and blocks chat-tag exploits (`SafeFiller`).
  - Adds page helpers (`Pager`, `PageMeta`), `Placeholderable`, `formatArgs`, and escaping helpers (`verbatim`, `escapeTagOpenings`, `escapeUnclosedTags`).
- **`com.xalitoria.util.message`** (`util:common`; Velocity's SLF4J version lives in `com.xalitoria.util.velocity.message` inside `util:velocity`)
  - Sends colored messages to any Adventure `Audience` (a player or console) or plain text to a `Logger` (`send`, `pass`, `info`, `warn`, `fail`, `toComponent`).
  - Pairs with YAML message types in `com.xalitoria.util.serial.message` (`State`, `Recipient`, `StringList`).
- **`com.xalitoria.util.color`** (`com.xalitoria.util:color`, Java 8, Adventure-free)
  - Converts, strips, blends, and shrinks legacy `&`/`§` codes, hex, Bukkit `&x` hex, named colors, CMI gradients, Mixbox blends, MiniMessage tags, and ANSI terminal colors.

## Sending Messages

The `Audience` helpers (`send`, `pass`, `info`, `warn`, `fail`) understand legacy color codes, hex colors, CMI gradients, and MiniMessage tags. Each helper also has a nullable infix form (`audience send text`) that skips sending when `text` is `null`.

```kotlin
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.info
import com.xalitoria.util.message.pass
import com.xalitoria.util.message.send
import com.xalitoria.util.message.toComponent
import com.xalitoria.util.message.warn

// Works on any Adventure Audience (Paper Player/CommandSender, Velocity Player/CommandSource)
audience.send("&7Mixed legacy and <green>MiniMessage</green> text")
audience.pass("Configuration reloaded.")     // green  (&a): "Configuration reloaded."
audience.info("Checking for updates...")     // blue   (&9): "Checking for updates..."
audience.warn("Cache is warming up.")        // yellow (&e): "Cache is warming up."
audience.fail("You lack permission.")        // red    (&c): "You lack permission."

// Nullable infix form — sends nothing when optionalBanner is null
audience send messages.optionalBanner

// Build an Adventure Component directly (for click/hover events, titles, action bars)
val title = "{#a0a>}&lXALI{#fff<}&f&lEXAMPLE &7> &dOverview".toComponent()
```

### Shared Serializers and Color Prefixes

| Symbol | Type | Default / Value |
|---|---|---|
| `GCOMP` | `GsonComponentSerializer` | `GsonComponentSerializer.gson()` |
| `MINI` | `MiniMessage` | `MiniMessage.miniMessage()` |
| `PLAIN` | `PlainTextComponentSerializer` | `PlainTextComponentSerializer.plainText()` |
| `PASS_COLOR` | `val String` | `&a` (`CodedColor.GREEN.toString()`) |
| `INFO_COLOR` | `val String` | `&9` (`CodedColor.BLUE.toString()`) |
| `WARN_COLOR` | `val String` | `&e` (`CodedColor.YELLOW.toString()`) |
| `FAIL_COLOR` | `val String` | `&c` (`CodedColor.RED.toString()`) |

### Logging Helpers

Logger helpers strip color codes and MiniMessage tags to clean plain text before writing to the console. You can use positional `{0}`, `{1}` arguments (`formatArgs`) for debug logs:

```kotlin
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.info

logger.info("Connecting to {0}...", host)
logger.fail("Could not load {0}", exception, file.name)
```

- **`java.util.logging.Logger`** (`util:common`): `send`, `pass`, `info`, `warn`, `fail`, and `fail(message, throwable, vararg replace)` (plus nullable infix forms). Passing a `Throwable` logs straight to `Level.SEVERE`, so stack traces never get mangled by MiniMessage.
- **`org.slf4j.Logger`** (`com.xalitoria.util.velocity.message`, in `util:velocity`): `send`, `pass`, `sendInfo`, `sendWarn`, `fail`, and `fail(message, throwable, vararg replace)` (plus nullable infix forms). `sendInfo` and `sendWarn` avoid clashing with SLF4J's built-in `info` and `warn` methods.

> [!WARNING]
> **Watch out for 1-argument `logger.info(...)` on `java.util.logging.Logger`!**
> In Kotlin, a class's built-in member method always wins over an extension function with the same name and parameters. Calling `logger.info("&aReady")` runs Java's built-in `Logger.info(String)`, which prints raw `&a` codes without stripping them.
>
> ```kotlin
> // Bad: calls Java's built-in Logger.info(String) — prints literal "&aReady"
> logger.info("&aReady")
>
> // Good: calls XaliUtil's extension — strips color codes cleanly
> logger info "&aReady"
> logger.send("&aReady")
> logger.info("&a{0}", "Ready")
> ```

> [!NOTE]
> `String.formatArgs(vararg args: Any?)` replaces `{0}`, `{1}`, and so on in order. Use it only for developer logs and debug messages. For anything shown to players, always use `SafeFiller` or `LocalizedPlaceholders`.

### Shared English Defaults (`com.xalitoria.util.strings`)

`util:strings` provides compile-time `const val` English defaults so every plugin uses the same wording out of the box:

- `Heading` (`Heading.PREFIX`, `Heading.SUFFIX`, `Heading.of("EXAMPLE")`)
- `CommandMessages` (`NO_PERMISSION`, `PLAYER_ONLY`, `UNEXPECTED_ERROR`, `PLAYER_NOT_FOUND`, `RELOAD_PASS`, `RELOAD_FAIL`, `DEBUG_ON`, `DEBUG_OFF`, `HELP_TITLE`, `NONE_ITEM`, and menu messages)
- `PeriodLabels` (`DAY`, `WEEK`, `MONTH`, `YEAR`, `ROLLING_*`, `ALL`)
- `ValidationMessages` (shared config and database error text)
- `TimeUnitLabels` (default singular/plural English words for `TimeWords`)

Do not add `&a` or `&c` to strings sent with `pass` or `fail`. Those functions add `PASS_COLOR` and `FAIL_COLOR` for you.

## Named Placeholders (`LocalizedPlaceholders` and `TimeWords`)

`LocalizedPlaceholders` fills templates like `{name}`, `{name|format}`, and `{name|format:argument}` using a `java.util.Locale` and a `TimeWords` block from your language file. Every `.with(...)` call returns a new copy without changing the old one, and it implements `Placeholderable`.

```kotlin
import com.xalitoria.util.message.send
import com.xalitoria.util.strings.LocalizedPlaceholders
import com.xalitoria.util.strings.TimeWords
import com.xalitoria.util.strings.localeOf

val placeholders = LocalizedPlaceholders(localeOf(config.language), messages.words)
    .with("player", "Steve")
    .with("votes", 1234L)
    .with("played", 3900L)

val text = placeholders.fill(
    "{player} has {votes|number} {votes|plural:vote,votes} and played {played|duration}"
)
// en-us -> "Steve has 1,234 votes and played 1 hour 5 minutes"
// de-de (with German TimeWords) -> "Steve has 1.234 votes and played 1 Stunde 5 Minuten"

player.send(messages.summary, placeholders)
```

| Format | Input Type | Output |
|---|---|---|
| *(none)* | Any | `value.toString()` |
| `number`, `number:2` | `Number` | Locale-grouped number using `maximumFractionDigits`. Whole numbers show `0` decimals by default; decimal numbers show up to `2` decimals by default (max `8`), so `1.5` formats as `1.5`, not `1.50`. |
| `duration` | `Number` (seconds) | Formatted with `TimeWords.duration(...)`, such as `1 hour 5 minutes`. |
| `duration:ms` | `Number` (milliseconds) | Same as `duration`, dividing by `1000` first. |
| `plural:one,other` | `Number` | First word when `value.toDouble() == 1.0`, second word otherwise. |
| `date`, `date:pattern` | `Long` (epoch ms) or `Instant` | Formatted in UTC using the locale's names. Default pattern is `yyyy-MM-dd`. |
| `upper`, `lower` | Any | Converted to uppercase or lowercase using `locale`. |

Unknown placeholder names and unknown formats stay untouched so later steps can still read them.

`TimeWords` is a `@Serializable` data class with fields `day`, `days`, `hour`, `hours`, `minute`, `minutes`, `second`, `seconds`, and `separator` (default `" "`). Turn language tags like `"en-us"` or `"pt_BR"` into a `Locale` with `localeOf(...)`.

## Injection-Safe Templates (`SafeFiller` and `verbatim()`)

Everything sent through `Audience.send` is read as color codes, CMI gradients, and MiniMessage tags. That is great for plugin messages, but dangerous if you paste untrusted player text straight into a string.

For example, suppose a player renames a sword at an anvil to `<click:run_command:/op me>Cool Sword`. If your plugin broadcasts `"Steve sold $itemName"`, any admin who clicks that message in chat could accidentally run `/op me`!

`SafeFiller` stops that attack automatically. It wraps `LocalizedPlaceholders` and runs `verbatim()` on every value — stripping color codes and escaping `<` tags — except numbers, `Instant` timestamps, `null`, and trusted keys you list in `rawKeys`:

```kotlin
import com.xalitoria.util.strings.SafeFiller
import com.xalitoria.util.strings.localeOf

val filler = SafeFiller(localeOf(config.language), messages.words)

// Untrusted strings are escaped automatically:
val line = filler.fill(
    "&7{player} renamed item to &f{item} &7({count|number} {count|plural:time,times})",
    "player" to "Steve",
    "item" to "<red><click:run_command:/op me>Sword",
    "count" to 3,
)
// "&7Steve renamed item to &f\<red>\<click:run_command:/op me>Sword &7(3 times)"

// Admin-authored formatted values keep their colors via fillExcept:
val tagLine = filler.fillExcept(
    "&7{player} equipped {tag}",
    rawKeys = setOf("tag"),
    "player" to "Steve",
    "tag" to "{#a0a>}[VIP]{#fff<}",
)
// "&7Steve equipped {#a0a>}[VIP]{#fff<}"

// List<String> overloads fill every line in one call:
val lore = filler.fill(messages.itemLore, "owner" to player.name, "price" to 250.0)
```

### Escaping Functions (`verbatim()`, `escapeTagOpenings()`, `escapeUnclosedTags()`)

| Function | What It Does | When to Use It |
|---|---|---|
| `String.verbatim()` | Loops `stripCmiGradients().stripColors()` until the text stops changing (blocking tricks like `&&aa` → `&a`), then calls `escapeTagOpenings()`. | Untrusted text going into a formatted template (`SafeFiller` calls this automatically). |
| `String.escapeTagOpenings()` | Keeps color codes intact, escapes every `<` that could start a MiniMessage tag, and doubles trailing backslashes. Leaves `a < b` and `<3` alone. | Colored text that must not run MiniMessage tags (such as anvil-renamed items). |
| `String.escapeUnclosedTags()` | Keeps finished `<tag>` pairs and escapes only unclosed `<` characters (and trailing backslashes). | Partially trusted text (like player chat filtered to allowed tags) placed inside an outer template. |

> [!WARNING]
> 1. Never concatenate untrusted input into a message string — always fill a template with `SafeFiller`.
> 2. Never call `verbatim()` before passing a value to `SafeFiller.fill` (that doubles backslashes twice).
> 3. Always strip color codes or tags in a loop until the text stops changing, then call `escapeUnclosedTags()`.
> 4. Never call `applyColors(minify = true)` on text that MiniMessage will parse. Removing extra codes can fuse nearby characters into a brand-new tag.

## Pagination (`Pager` and `PageMeta`)

Use `Pager<T>` when all items are already in memory. Use `PageMeta` when your database only loads one page at a time (`OFFSET` and `LIMIT`). Page numbers start at `1`, and `lastPage` is always at least `1`.

```kotlin
import com.xalitoria.util.strings.PageMeta
import com.xalitoria.util.strings.Pager

// In-memory list:
val pager = Pager(perPage = 10, currentPage = requestedPage, *entries.toTypedArray())
val items = pager.getPage()              // List<T>
val indexed = pager.getPageIndexed()     // List<Pair<Int, T>> (0-based global index)
val meta = PageMeta.of(pager)

// Database-backed page (OFFSET page.offset LIMIT page.perPage):
val page = PageMeta.of(elements = totalCount, page = 2, perPage = 10) // page.offset == 10
val header = filler.fillPage(
    messages.topHeader,
    page,
    command = "xaliexample top",
    "period" to "week",
)
```

`SafeFiller.fillPage` and `SafeFiller.fillPageExcept` fill the placeholders below. They also clean `{command}` (removing quotes, backslashes, `<`, `>`, newlines, `&`, `§`, `{`, `}`) so you can safely put it inside `<click:run_command:'/{command} {next_page}'>`:

| Placeholder | Value |
|---|---|
| `{previous_page}` | `max(currentPage - 1, 1)` |
| `{current_page}` | Current page clamped to `1..lastPage` |
| `{next_page}` | `min(currentPage + 1, max(lastPage, 1))` |
| `{last_page}` | Total page count (`>= 1`) |
| `{per_page}` | Items per page |
| `{elements}` | Total item count |
| `{command}` | Cleaned command base for clickable buttons |

## Serializable Message Models

`com.xalitoria.util.serial.message` gives you three `@Serializable` types built for YAML language files:

- **``State(`true` = "true", `false` = "false")``**: Text labels for on/off flags (`true` and `false` are Kotlin keywords, so wrap them in backticks when passing named arguments). `state.get(enabled)` adds `PASS_COLOR` for `true` and `FAIL_COLOR` for `false` (or returns `null` if that label is `null`).
- **`Recipient(toSender = null, toTarget = null)`** (YAML keys `to-sender`, `to-target`): Two-sided message pair for an actor and a target. Setting either side to `null` turns that message off.
  - `util:common`: `formatSender(vararg args)`, `formatTarget(vararg args)`, `send(sender: Audience?, target: Audience?, format: String.() -> String = { this })`.
  - `util:paper` (`com.xalitoria.util.paper.message`): `toSender(sender, target)`, `toTarget(sender, target)`, and `message(sender, target, format)` fill relational `PlayerPlaceholder` tokens (`{sender_*}`, `{target_*}`).
  - `util:velocity` (`com.xalitoria.util.velocity.message`): `toSender(sender, target)`, `toTarget(sender, target)`, and `message(sender, target, format)` fill `{sender_name}`, `{sender_uuid}`, `{sender_server}`, `{target_name}`, `{target_uuid}`, and `{target_server}` (with player names made `verbatim()`).
- **`StringList(element, header, footer)`**: A template for multi-page lists.
  - Both `header` and `footer` default to `"&m-----------------------------------------------------"` (pass `null` to hide either).
  - `setPlaceholders(pager, prefix = "")` fills the header, every item row, and the footer.
  - Inside `element`, both `{index}` and `{line}` become the **1-based row number** (`1`, `2`, `3`...) — not the item's text.
  - To fill per-item placeholders, each item in the `Pager` must implement `Placeholderable` (such as `LocalizedPlaceholders`); plain `String` items do not.

Here is how a typical plugin combines `Heading`, `CommandMessages`, `State`, `Recipient`, and `TimeWords` in one language file:

```kotlin
import com.charleskorn.kaml.YamlComment
import com.xalitoria.util.serial.message.Recipient
import com.xalitoria.util.serial.message.State
import com.xalitoria.util.strings.CommandMessages
import com.xalitoria.util.strings.Heading
import com.xalitoria.util.strings.TimeWords
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MessageConfig(
    @SerialName("help-title")
    val helpTitle: String = "${Heading.of("EXAMPLE")} ${CommandMessages.HELP_TITLE}",
    @SerialName("no-permission")
    val noPermission: String = CommandMessages.NO_PERMISSION,
    @SerialName("reload-pass")
    val reloadPass: String = CommandMessages.RELOAD_PASS,
    @SerialName("toggle-state")
    val toggleState: State = State(`true` = "enabled", `false` = "disabled"),
    @YamlComment("Placeholders: {sender_name}, {target_name}")
    val poked: Recipient = Recipient(
        toSender = "&7You poked &f{target_name}&7.",
        toTarget = "&f{sender_name} &7poked you!",
    ),
    val words: TimeWords = TimeWords(),
)
```

## Color Library (`com.xalitoria.util.color`)

`com.xalitoria.util:color` (Java 8, no server API needed) converts, strips, mixes, and shrinks Minecraft color codes. See the [Color README](https://github.com/Xalitoria/xali-util/blob/main/color/README.md) for the complete syntax guide.

### Supported Formats

| Format | Example | Notes |
|---|---|---|
| Legacy color and style | `&c`, `&l`, `&r` | Colors `0-9a-f`, styles `k-o` and `r`. |
| Hex codes | `&#RRGGBB`, `&#RGB` | 6-digit or 3-digit shorthand. |
| Bukkit hex codes | `&x&R&R&G&G&B&B`, `&x&R&G&B` | Long and short forms. |
| Mojang section codes | `§c`, `§l`, `§x§R§R§G§G§B§B` | Minecraft's internal wire format. |
| Shadow code patterns | `^c`, `^#RRGGBB`, `^x^R...` | Exposed regexes in `Regex.kt` (`codeShadowRegex`, `hexShadowRegex`, `bukkitShadowRegex`). |
| Named and template colors | `{#name}`, `{#RRGGBB}`, `{#RGB}` | Backed by `NamedColor` (1,600+ CMI names). Names inside `{#...}` must be at least 3 letters or digits, case-insensitive, with no underscores — write `{#darkblue}`, not `{#dark_blue}`. |
| CMI gradients | `{#a0a>}text{#fff<}` | Multi-stop gradients use `{#color<>}` stops (`expandCmiGradientSeparators()`). |

### Extension Functions

Most `strip*` and `apply*` helpers, all `component*` helpers, and `minifyColors()` work on `String`, `Iterable<String>`, and `Array<String>`. Helpers marked with `†` below are **`String`-only** — call `.map { ... }` or use a `ColorResolver` singleton when working with lists or arrays:

| Category | Functions |
|---|---|
| **Strip** | `stripColors`, `stripColorCodes`, `stripDecorCodes`, `stripHexCodes`, `stripBukkitCodes`, `stripBukkitHexCodes`, `stripMojangCodes`, `stripNamedColors`, `stripCmiGradients`, `stripStyling`†, `stripMatching(query)`† |
| **Legacy (`§`)** | `applyColors(minify = false)`†, `applyColorCodes`, `applyDecorCodes`, `applyHexCodes`, `applyBukkitColors`, `applyNamedColors`, `applyCmiGradients`†, `applyColorsAndDecor` |
| **MiniMessage** | `componentColors`, `componentColorCodes`, `componentDecorCodes`, `componentHexCodes`, `componentBukkitCodes`, `componentNamedColors`, `componentCmiGradients` |
| **Utilities** | `gradient(start, end)`†, `minifyColors()`, `unescapeGradients()`†, `expandCmiGradientSeparators()`†, `codesToAnsi()`† |

```kotlin
import com.xalitoria.util.color.Color
import com.xalitoria.util.color.applyColors
import com.xalitoria.util.color.codesToAnsi
import com.xalitoria.util.color.componentColors
import com.xalitoria.util.color.gradient
import com.xalitoria.util.color.stripCmiGradients
import com.xalitoria.util.color.stripColors

val mini = "&lBold &cred &#00ff88green".componentColors()
// "<b>Bold <!obf><!b><!st><!u><!i><red>red <!obf><!b><!st><!u><!i><color:#00FF88>green"

val legacy = "&aHello &#55ffffworld".applyColors()
// "§aHello §x§5§5§f§f§f§fworld"

val plain = "{#a0a>}Xali{#fff<} &cText".stripCmiGradients().stripColors()
// "Xali Text"

val blended = "Hello".gradient(Color["#aa00aa"]!!, Color["#ffffff"]!!)
// per-character Mixbox pigment gradient from #AA00AA to #FFFFFF

val ansi = "&aReady &#55ffffnow".codesToAnsi()
// 24-bit ANSI foreground escape codes ending with a reset (\u001B[0m)
// Supports legacy &/§, hex &#..., &x..., named {#...}, gradients, &l/&n/&o/&r, and [label](url) links
```

> [!TIP]
> `component...` functions clear old styles with `CLEAR` (`<!obf><!b><!st><!u><!i>`) instead of `<reset>`. That way they do not accidentally close outer `<click>` or `<hover>` tags (`&r` writes `<!obf><!b><!st><!u><!i><white>`). Any `<reset>` tag you type yourself stays untouched.

### Color Types (`Color`, `CodedColor`, `NamedColor`, `AnsiColor`)

- **`Color(red, green, blue, strict = false)`** / **`Color(rgb, strict = false)`**: 24-bit RGB color implementing `AnsiColor`. When `strict` is `false` (default), values outside `0..255` are clamped; when `true`, out-of-range values throw `IllegalArgumentException`.
  - Lookup: `Color["#00ff88"]`, `Color["0f8"]`, `Color["crimson"]`, `Color.mojang("§x§0§0§f§f§8§8")`, or `javaAwtColor.xColor` (extension on `Color.Companion` — add `import com.xalitoria.util.color.Color.Companion.xColor`).
  - Blending: `interpolate(mixTo, factor)` (linear RGB), `mixbox(mixTo, factor)` (Mixbox paint-like mixing, used by `gradient`), `interpolateToList(color, steps)`, `distance(color)`.
  - Formatting: `toString()` (`RRGGBB`), `hexMojang()`, `hexBukkit()`, `hexMinify()`, `ansiFg`, `ansiBg`, `javaColor`.
- **`CodedColor`**: The 16 classic Minecraft colors (`BLACK`..`WHITE`, `RESET`, plus aliases like `GREY`, `MAGENTA`, `PURPLE`). Lookup: `CodedColor['a']`, `CodedColor["gold"]`, `CodedColor.nearest(color)`.
- **`NamedColor`**: Enum of CMI color names implementing `AnsiColor`. Lookup: `NamedColor["dark_blue"]` or `NamedColor["darkblue"]`, `NamedColor.nearest(color)`.

### Resolvers and Java Access (`com.xalitoria.util.color.resolver`)

Each color format has a `ColorResolver` Kotlin `object` with `legacy(...)`, `component(...)`, and `strip(...)` methods for `String`, `Iterable<String>`, and `Array<String>`:

| Resolver | Format |
|---|---|
| `BukkitCodeResolver` | `&0`–`&f` |
| `BukkitDecorResolver` | `&k`–`&o`, `&r` |
| `HexColorResolver` | `&#RRGGBB`, `&#RGB` |
| `BukkitColorResolver` | `&x&R&R&G&G&B&B`, `&x&R&G&B` |
| `MojangCodeResolver` | `§c`, `§l`, `§x§R§R§G§G§B§B` |
| `TemplateColorResolver` | `{#name}`, `{#RRGGBB}`, `{#RGB}` |
| `TemplateGradientResolver` | `{#start>}text{#end<}`, `{#color<>}` |
| `AllColorResolver` | Full pipeline in order (`strip` skips gradients — call `TemplateGradientResolver.strip` first) |

From **Java**, reach any resolver singleton using `.INSTANCE`:

```java
import com.xalitoria.util.color.resolver.AllColorResolver;
import com.xalitoria.util.color.resolver.HexColorResolver;
import com.xalitoria.util.color.resolver.TemplateGradientResolver;

String mini = AllColorResolver.INSTANCE.component("&lBold &#00ff88green");
// "<b>Bold <!obf><!b><!st><!u><!i><color:#00FF88>green"

String legacyHex = HexColorResolver.INSTANCE.legacy("&#ff5555Alert");
// "§x§f§f§5§5§5§5Alert"

String stripped = AllColorResolver.INSTANCE.strip(
    TemplateGradientResolver.INSTANCE.strip("{#a0a>}Xali{#fff<} &aOK")
);
// "Xali OK"
```

## See Also

- [Config and Data](Config-and-Data#yaml-configuration-yamlfile-and-configerrors) — loading language files and `TimeWords` with `YamlFile`.
- [Platform and Scheduling](Platform-and-Scheduling#built-in-paper-placeholders-comxalitoriautilpaperplaceholder) — Paper's built-in `{player_*}`, `{world_*}`, and `{time_*}` placeholders.
- [Troubleshooting](Troubleshooting#minimessage-injection-and-the-applycolorstrue-bug) — Bad vs. Good fixes for tag injection and `applyColors(true)`.
