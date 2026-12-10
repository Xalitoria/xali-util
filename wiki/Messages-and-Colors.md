# Messages and Colors

Player-facing text and color conversion are split across two packages:

- **`com.xalitoria.util.message`** (`util:common`, plus SLF4J extensions in `util:velocity`) — `Audience` and `Logger` messaging, localized named placeholders, injection-safe template filling, pagination, and serializable message models.
- **`com.xalitoria.util.color`** (`com.xalitoria:color`, Java 8) — legacy `&`/`§` codes, hex, Bukkit `&x` hex, named colors, CMI gradients, Mixbox pigment mixing, MiniMessage conversion, and ANSI terminal output.

## Sending messages

The `Audience` helpers (`send`, `pass`, `info`, `warn`, `fail`) parse legacy codes, hex colors, CMI gradients, and MiniMessage tags. Each helper also provides a nullable infix overload (`audience send text`) that does nothing when `text` is `null`.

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
audience.info("Connecting to {0}...", host)  // blue   (&9): "Connecting to db.local..."
audience.warn("Cache is warming up.")        // yellow (&e): "Cache is warming up."
audience.fail("You lack permission.")        // red    (&c): "You lack permission."

// Nullable infix form — sends nothing when optionalBanner is null
audience send messages.optionalBanner

// Build an Adventure Component directly (for click/hover events, titles, action bars)
val title = "{#a0a>}&lXALI{#fff<}&f&lEXAMPLE &7> &dOverview".toComponent()
```

### Shared serializers and default color prefixes

| Symbol | Type | Default / Value |
|---|---|---|
| `GCOMP` | `GsonComponentSerializer` | `GsonComponentSerializer.gson()` |
| `MINI` | `MiniMessage` | `MiniMessage.miniMessage()` |
| `PLAIN` | `PlainTextComponentSerializer` | `PlainTextComponentSerializer.plainText()` |
| `PASS_COLOR` | `var String` | `&a` (`CodedColor.GREEN.toString()`) |
| `INFO_COLOR` | `var String` | `&9` (`CodedColor.BLUE.toString()`) |
| `WARN_COLOR` | `var String` | `&e` (`CodedColor.YELLOW.toString()`) |
| `FAIL_COLOR` | `var String` | `&c` (`CodedColor.RED.toString()`) |

### Logging helpers

Logger extensions strip color codes and MiniMessage tags to plain text before logging:

- **`java.util.logging.Logger`** (`util:common`): `send`, `pass`, `info`, `warn`, `fail`, and `fail(message, throwable, vararg replace)` (plus nullable infix overloads). Passing a `Throwable` calls `Logger.log(Level.SEVERE, rendered, throwable)` so stack traces never pass through MiniMessage.
- **`org.slf4j.Logger`** (`util:velocity`): `send`, `pass`, `sendInfo`, `sendWarn`, `fail`, and `fail(message, throwable, vararg replace)` (plus nullable infix overloads). `sendInfo` and `sendWarn` avoid shadowing SLF4J's `info`/`warn`.

> [!NOTE]
> **Heading convention**: `util` does not define a global `HEAD` constant because each plugin puts its own name in the banner (`const val HEAD = "{#a0a>}&lXALI{#fff<}&f&l<NAME> &7>"` followed by a `&d` title). Do not put `&a` or `&c` inside messages sent with `pass` or `fail`, as those functions prepend `PASS_COLOR`/`FAIL_COLOR` automatically.

`String.formatArgs(vararg args: Any?)` replaces `{0}`, `{1}`, ... sequentially and is for debug logs only. Use `LocalizedPlaceholders` and `SafeFiller` for player-facing messages.

## Named placeholders (`LocalizedPlaceholders` and `TimeWords`)

`LocalizedPlaceholders` formats `{name}`, `{name|format}`, and `{name|format:argument}` templates using a `java.util.Locale` and a serializable `TimeWords` block from the language file. Instances are immutable (`.with(...)` returns a new copy) and implement `Placeholderable`.

```kotlin
import com.xalitoria.util.message.LocalizedPlaceholders
import com.xalitoria.util.message.TimeWords
import com.xalitoria.util.message.localeOf
import com.xalitoria.util.message.send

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
| `number`, `number:2` | `Number` | Locale-grouped number; 0 decimals by default for integers, 2 for floating-point (max 8). |
| `duration` | `Number` (seconds) | Formatted with `TimeWords.duration(...)`, e.g. `1 hour 5 minutes`. |
| `duration:ms` | `Number` (milliseconds) | Same as `duration`, dividing by `1000`. |
| `plural:one,other` | `Number` | First word when `value.toDouble() == 1.0`, second otherwise. |
| `date`, `date:pattern` | `Long` (epoch ms) or `Instant` | Formatted in UTC using the locale's names; default pattern `yyyy-MM-dd`. |
| `upper`, `lower` | Any | Case-converted with `locale`. |

Unknown placeholder names and unknown formats remain unchanged so positional tokens or later expanders still see them.

`TimeWords` is a `@Serializable` data class with fields `day`, `days`, `hour`, `hours`, `minute`, `minutes`, `second`, `seconds`, and `separator` (default `" "`). Convert language codes such as `"en-us"` or `"pt_BR"` with `localeOf(...)`.

## Injection-safe templates (`SafeFiller` and `verbatim()`)

Messages sent through `Audience.send` are parsed as color codes, CMI gradients, and MiniMessage tags. Inserting untrusted text directly (player names, anvil-renamed items, ban reasons, PlaceholderAPI values) allows tag injection such as `<click:run_command:/op me>`.

`SafeFiller` wraps `LocalizedPlaceholders` and applies `verbatim()` to every value except `Number`, `Instant`, `null`, and keys listed in `rawKeys`:

```kotlin
import com.xalitoria.util.message.SafeFiller
import com.xalitoria.util.message.localeOf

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

### How `verbatim()`, `escapeTagOpenings()`, and `escapeUnclosedTags()` work

| Function | Behavior | Use when |
|---|---|---|
| `String.verbatim()` | Loops `stripCmiGradients().stripColors()` until unchanged (defeating nested codes like `&&aa` → `&a`), then calls `escapeTagOpenings()`. | Inserting untrusted text into a formatted template (automatic in `SafeFiller`). |
| `String.escapeTagOpenings()` | Keeps color codes intact, escapes every `<` that could open a MiniMessage tag (including unclosed `<`), and doubles trailing backslashes. Leaves `a < b` and `<3` alone. | Colored text that must not open MiniMessage tags (such as anvil-renamed item names). |
| `String.escapeUnclosedTags()` | Keeps complete `<tag>` pairs and escapes only unclosed `<` characters (and trailing backslashes). | Partially trusted text (such as player chat stripped to permitted tags) embedded inside a wrapper template. |

> [!WARNING]
> 1. Never concatenate untrusted input into a message template — fill it through `SafeFiller`.
> 2. Never call `verbatim()` before passing a value to `SafeFiller.fill` (it double-escapes backslashes).
> 3. Always strip color codes or tags in a loop until the string stops changing, then call `escapeUnclosedTags()`.
> 4. Never call `applyColors(minify = true)` on text that will be parsed by MiniMessage — removing redundant codes can join adjacent characters into a new tag.

## Pagination (`Pager` and `PageMeta`)

Use `Pager<T>` for in-memory lists and `PageMeta` for database-backed slices (`OFFSET`/`LIMIT`). Pages are 1-based and `lastPage` is always at least `1`.

```kotlin
import com.xalitoria.util.message.PageMeta
import com.xalitoria.util.message.Pager

// In-memory collection:
val pager = Pager(perPage = 10, currentPage = requestedPage, *entries.toTypedArray())
val items = pager.getPage()              // List<T>
val indexed = pager.getPageIndexed()     // List<Pair<Int, T>> (0-based global index)
val meta = PageMeta.of(pager)

// Database-backed query (OFFSET page.offset LIMIT page.perPage):
val page = PageMeta.of(elements = totalCount, page = 2, perPage = 10) // page.offset == 10
val header = filler.fillPage(
    messages.topHeader,
    page,
    command = "xaliexample top",
    "period" to "week",
)
```

`SafeFiller.fillPage` and `SafeFiller.fillPageExcept` populate these tokens (stripping quotes, backslashes, `<`, `>`, newlines, `&`, `§`, `{`, `}` from `{command}` for safe use inside `<click:run_command:'/{command} {next_page}'>`):

| Placeholder | Value |
|---|---|
| `{previous_page}` | `max(currentPage - 1, 1)` |
| `{current_page}` | Clamped current page (`1..lastPage`) |
| `{next_page}` | `min(currentPage + 1, max(lastPage, 1))` |
| `{last_page}` | Total page count (`>= 1`) |
| `{per_page}` | Items per page |
| `{elements}` | Total element count |
| `{command}` | Sanitized command base for clickable buttons |

## Serializable message models

`com.xalitoria.util.serial.message` provides three `@Serializable` YAML message types:

- **`State(true = "true", false = "false")`**: Boolean labels. `state.get(enabled)` prepends `PASS_COLOR` for `true` and `FAIL_COLOR` for `false` (or returns `null` if that side is `null`).
- **`Recipient(toSender = null, toTarget = null)`** (YAML keys `to-sender`, `to-target`): Actor/target template pair where `null` silences either side.
  - `util:common`: `formatSender(vararg args)`, `formatTarget(vararg args)`, `send(sender: Audience?, target: Audience?, format: String.() -> String = { this })`.
  - `util:paper`: `toSender(sender, target)`, `toTarget(sender, target)`, and `message(sender, target, format)` expand relational `PlayerPlaceholder` tokens (`{sender_*}`, `{target_*}`).
  - `util:velocity`: `toSender(sender, target)`, `toTarget(sender, target)`, and `message(sender, target, format)` expand `{sender_name}`, `{sender_uuid}`, `{sender_server}`, `{target_name}`, `{target_uuid}`, and `{target_server}` (with usernames passed through `verbatim()`).
- **`StringList(element, header, footer)`**: Paged list template. `setPlaceholders(pager, prefix = "")` renders `header`, each item line (`{index}`, `{line}`, pager metadata, and any element implementing `Placeholderable`), and `footer`.

## Color library (`com.xalitoria.util.color`)

`com.xalitoria:color` (Java 8, no server dependency) converts, strips, mixes, and minifies Minecraft color syntax. See the [Color README](https://github.com/Xalitoria/xali-util/blob/main/color/README.md) for the full syntax specification.

### Supported formats

| Format | Example | Notes |
|---|---|---|
| Legacy color & decoration | `&c`, `&l`, `&r` | Colors `0-9a-f`, decorations `k-o` and `r`. |
| Hex codes | `&#RRGGBB`, `&#RGB` | 6-digit or 3-digit shorthand. |
| Bukkit hex codes | `&x&R&R&G&G&B&B`, `&x&R&G&B` | Long and short forms. |
| Mojang section codes | `§c`, `§l`, `§x§R§R§G§G§B§B` | Client wire format. |
| Shadow code patterns | `^c`, `^#RRGGBB`, `^x^R...` | Exposed regexes in `Regex.kt` (`codeShadowRegex`, `hexShadowRegex`, `bukkitShadowRegex`). |
| Named & template colors | `{#name}`, `{#RRGGBB}`, `{#RGB}` | Backed by `NamedColor` (1,600+ CMI color names, case- and underscore-insensitive). |
| CMI gradients | `{#a0a>}text{#fff<}` | Multi-stop gradients use `{#color<>}` separators (`expandCmiGradientSeparators()`). |

### Extension functions

All conversion and stripping extensions accept `String`, `Iterable<String>`, and `Array<String>`:

| Category | Functions |
|---|---|
| **Strip** | `stripColors`, `stripColorCodes`, `stripDecorCodes`, `stripHexCodes`, `stripBukkitCodes`, `stripBukkitHexCodes`, `stripMojangCodes`, `stripNamedColors`, `stripCmiGradients`, `stripStyling`, `stripMatching(color)` |
| **Legacy (`§`)** | `applyColors(minify = false)`, `applyColorCodes`, `applyDecorCodes`, `applyHexCodes`, `applyBukkitColors`, `applyNamedColors`, `applyCmiGradients`, `applyColorsAndDecor` |
| **MiniMessage** | `componentColors`, `componentColorCodes`, `componentDecorCodes`, `componentHexCodes`, `componentBukkitCodes`, `componentNamedColors`, `componentCmiGradients` |
| **Utilities** | `gradient(start, end)`, `minifyColors()`, `unescapeGradients()`, `expandCmiGradientSeparators()`, `codesToAnsi()` |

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
// ANSI escape codes for terminal output
```

> [!TIP]
> `component...` functions clear prior decorations with `CLEAR` (`<!obf><!b><!st><!u><!i>`) rather than `<reset>`, because `<reset>` would close outer `<click>` or `<hover>` tags (`&r` emits `<!obf><!b><!st><!u><!i><white>`). Explicit `<reset>` tags in input remain untouched.

### Color types (`Color`, `CodedColor`, `NamedColor`, `AnsiColor`)

- **`Color(red, green, blue, strict = false)`** / **`Color(rgb, strict = false)`**: 24-bit RGB color implementing `AnsiColor`.
  - Lookup: `Color["#00ff88"]`, `Color["0f8"]`, `Color["crimson"]`, `Color.mojang("§x§0§0§f§f§8§8")`, `javaAwtColor.xColor`.
  - Blending: `interpolate(mixTo, factor)` (linear RGB), `mixbox(mixTo, factor)` (Mixbox pigment mixing, used by `gradient`), `interpolateToList(color, steps)`, `distance(color)`.
  - Formatting: `toString()` (`RRGGBB`), `hexMojang()`, `hexBukkit()`, `hexMinify()`, `ansiFg`, `ansiBg`, `javaColor`.
- **`CodedColor`**: The 16 legacy colors (`BLACK`..`WHITE`, `RESET`, and aliases such as `GREY`, `MAGENTA`, `PURPLE`). Lookup: `CodedColor['a']`, `CodedColor["gold"]`, `CodedColor.nearest(color)`.
- **`NamedColor`**: CMI named color enum implementing `AnsiColor`. Lookup: `NamedColor["dark_blue"]` / `NamedColor["darkblue"]`, `NamedColor.nearest(color)`.

### Resolvers and Java access (`com.xalitoria.util.color.resolver`)

Each format is backed by a `ColorResolver` Kotlin `object` exposing `legacy(...)`, `component(...)`, and `strip(...)` for `String`, `Iterable<String>`, and `Array<String>`:

| Resolver | Format |
|---|---|
| `BukkitCodeResolver` | `&0`–`&f` |
| `BukkitDecorResolver` | `&k`–`&o`, `&r` |
| `HexColorResolver` | `&#RRGGBB`, `&#RGB` |
| `BukkitColorResolver` | `&x&R&R&G&G&B&B`, `&x&R&G&B` |
| `MojangCodeResolver` | `§c`, `§l`, `§x§R§R§G§G§B§B` |
| `TemplateColorResolver` | `{#name}`, `{#RRGGBB}`, `{#RGB}` |
| `TemplateGradientResolver` | `{#start>}text{#end<}`, `{#color<>}` |
| `AllColorResolver` | Full ordered pipeline (`strip` excludes gradients — run `TemplateGradientResolver.strip` first) |

From **Java**, access any resolver singleton through `.INSTANCE`:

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

## See also

- [Config and Data](Config-and-Data#yaml-configuration-yamlfile-and-configerrors) — loading language files and `TimeWords` with `YamlFile`.
- [Platform and Scheduling](Platform-and-Scheduling#built-in-paper-placeholders-comxalitoriautilbukkitplaceholder) — Paper's built-in `{player_*}`, `{world_*}`, and `{time_*}` placeholders.
- [Troubleshooting](Troubleshooting#minimessage-injection-and-the-applycolorstrue-bug) — Bad vs. Good fixes for injection defense and `applyColors(true)`.
