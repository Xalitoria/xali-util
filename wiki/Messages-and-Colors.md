# Messages and Colors

XaliUtil handles all player-facing text and color conversion through two packages:

- **`com.xalitoria.util.message`** (`util:common`, with SLF4J extensions in `util:velocity`) — Adventure `Audience` and `Logger` messaging, named localized placeholders, injection-safe template filling, pagination, and serializable message models.
- **`com.xalitoria.util.color`** (`com.xalitoria:color`, Java 8) — legacy `&`/`§` codes, hex, Bukkit `&x` hex, named colors, CMI gradients, Mixbox pigment blending, MiniMessage conversion, and ANSI terminal output.

## Sending messages (`com.xalitoria.util.message`)

### Shared serializers and default color prefixes

`com.xalitoria.util.message` exposes shared Adventure serializers and configurable default color prefixes:

| Symbol | Type | Default / Value |
|---|---|---|
| `GCOMP` | `GsonComponentSerializer` | `GsonComponentSerializer.gson()` |
| `MINI` | `MiniMessage` | `MiniMessage.miniMessage()` |
| `PLAIN` | `PlainTextComponentSerializer` | `PlainTextComponentSerializer.plainText()` |
| `PASS_COLOR` | `var String` | `&a` (`CodedColor.GREEN.toString()`) |
| `INFO_COLOR` | `var String` | `&9` (`CodedColor.BLUE.toString()`) |
| `WARN_COLOR` | `var String` | `&e` (`CodedColor.YELLOW.toString()`) |
| `FAIL_COLOR` | `var String` | `&c` (`CodedColor.RED.toString()`) |

### `Audience` and `Logger` helpers

Every helper accepts either a vararg positional list (`formatArgs`) or a nullable `String?` infix form (which skips `null`, making optional/silenced config messages trivial):

```kotlin
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.info
import com.xalitoria.util.message.pass
import com.xalitoria.util.message.send
import com.xalitoria.util.message.toComponent
import com.xalitoria.util.message.warn

// Adventure Audience (Paper Player, CommandSender, Velocity Player/CommandSource, etc.)
audience.send("&7Plain or MiniMessage <green>text</green>")
audience.pass("Configuration reloaded.")     // prefixed with PASS_COLOR (&a)
audience.info("Connecting to {0}...", host)  // prefixed with INFO_COLOR (&9)
audience.warn("Cache is warming up.")        // prefixed with WARN_COLOR (&e)
audience.fail("You lack permission.")        // prefixed with FAIL_COLOR (&c)

// Nullable infix form — sends nothing when the config template is null
audience send messages.optionalBanner

// Convert directly to an Adventure Component (for click/hover builders or titles)
val component = "{#a0a>}&lXALI{#fff<}&f&lEXAMPLE &7> &dOverview".toComponent()
```

Logging extensions strip color codes and MiniMessage tags to plain text before emitting to the logger:

- **`java.util.logging.Logger`** (`util:common`): `send`, `pass`, `info`, `warn`, `fail`, and `fail(message, throwable, vararg replace)` (plus nullable infix variants). `fail` with a `Throwable` passes the exception directly to `Logger.log(Level.SEVERE, rendered, throwable)` so stack traces never run through MiniMessage.
- **`org.slf4j.Logger`** (`util:velocity`): `send`, `pass`, `sendInfo`, `sendWarn`, `fail`, and `fail(message, throwable, vararg replace)` (plus nullable infix variants). `sendInfo` and `sendWarn` avoid shadowing SLF4J's built-in `info`/`warn` methods.

> [!NOTE]
> **Xali `HEAD` heading convention**: `util` does not define a global `HEAD` constant because each plugin puts its own name in the banner. Across Xali plugins, headings follow the convention `const val HEAD = "{#a0a>}&lXALI{#fff<}&f&l<NAME> &7>"` followed by a `&d` title (for example, `"$HEAD &dTop Players"`). Avoid putting `&a`/`&c` inside messages always sent with `pass`/`fail`, since those functions prepend `PASS_COLOR`/`FAIL_COLOR` automatically.

`String.formatArgs(vararg args: Any?)` replaces `{0}`, `{1}`, ... sequentially and is intended for debug logs, not player-facing templates. Use `LocalizedPlaceholders` and `SafeFiller` for all player-facing messages.

## Named placeholders (`LocalizedPlaceholders` and `TimeWords`)

`LocalizedPlaceholders` fills `{name}`, `{name|format}`, and `{name|format:argument}` templates using a `java.util.Locale` and a serializable `TimeWords` block from the language file. It is immutable — `.with(...)` returns a new copy — and implements `Placeholderable`.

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
// en-us: "Steve has 1,234 votes and played 1 hour 5 minutes"

// Direct Audience extension:
player.send(messages.summary, placeholders)
```

| Format | Input Type | Output |
|---|---|---|
| *(none)* | Any | `value.toString()` |
| `number`, `number:2` | `Number` | Locale-grouped number; default 0 decimals for whole numbers, 2 for floating-point (max 8). |
| `duration` | `Number` (seconds) | Formatted via `TimeWords.duration(...)`, e.g. `1 hour 5 minutes`. |
| `duration:ms` | `Number` (milliseconds) | Same as `duration`, dividing by `1000`. |
| `plural:one,other` | `Number` | First choice when `value.toDouble() == 1.0`, second choice otherwise. |
| `date`, `date:pattern` | `Long` (epoch ms) or `Instant` | Formatted in UTC using the locale's names; default pattern `yyyy-MM-dd`. |
| `upper`, `lower` | Any | Converted using `locale`. |

Unknown placeholder names and unknown format names are left untouched in the template so positional placeholders or downstream expanders still see them.

`TimeWords` is a `@Serializable` data class with fields `day`, `days`, `hour`, `hours`, `minute`, `minutes`, `second`, `seconds`, and `separator` (default `" "`). Use `localeOf("en-us")` or `localeOf("pt_BR")` to turn a language code into a `Locale`.

## Injection-safe templates (`SafeFiller` and `verbatim()`)

Every message sent through `Audience.send` is parsed as color codes, CMI gradients, and MiniMessage tags. If an untrusted value — a player username, item anvil name, ban reason, or PlaceholderAPI result — is inserted unescaped, a player can inject `<click:run_command:/op me>` or fake chat colors.

`SafeFiller` wraps `LocalizedPlaceholders` and automatically runs `verbatim()` on every value except `Number`, `Instant`, `null`, and keys explicitly listed in `rawKeys`:

```kotlin
import com.xalitoria.util.message.PageMeta
import com.xalitoria.util.message.SafeFiller
import com.xalitoria.util.message.localeOf

val filler = SafeFiller(localeOf(config.language), messages.words)

// Every string value is made verbatim automatically:
val line = filler.fill(
    "&7{player} renamed item to &f{item} &7({count|number} {count|plural:time,times})",
    "player" to player.name,
    "item" to untrustedItemName,
    "count" to 3,
)

// Admin-authored formatted values keep their colors via fillExcept:
val tagLine = filler.fillExcept(
    "&7{player} equipped {tag}",
    rawKeys = setOf("tag"),
    "player" to player.name,
    "tag" to adminFormattedTagDisplay,
)

// List<String> overloads fill every line in one pass:
val lore = filler.fill(messages.itemLore, "owner" to player.name, "price" to 250.0)
```

### How `verbatim()`, `escapeTagOpenings()`, and `escapeUnclosedTags()` work

| Function | Behavior | When to use |
|---|---|---|
| `String.verbatim()` | Repeatedly runs `stripCmiGradients().stripColors()` until nothing changes (defeating nested payloads like `&&aa` → `&a`), then calls `escapeTagOpenings()`. | Any untrusted text inserted into a formatted template (automatically called by `SafeFiller`). |
| `String.escapeTagOpenings()` | Leaves color codes intact, escapes every `<` that could start a MiniMessage tag (including unclosed `<` that a later `>` in the template could close), and doubles trailing backslashes. Leaves `a < b` and `<3` alone. | Colored text that must not invoke MiniMessage tags (such as anvil-renamed item display names). |
| `String.escapeUnclosedTags()` | Leaves complete `<tag>` pairs intact and escapes only unclosed `<` characters (and trailing backslashes). | Partially trusted text (such as player chat already stripped to permitted tags) before embedding it inside a larger template. |

> [!WARNING]
> **Injection defense rules**:
> 1. Never concatenate player input directly into a message string — always fill a template with `SafeFiller`.
> 2. Never pre-escape a value with `verbatim()` before passing it to `SafeFiller.fill` (it would double-escape backslashes).
> 3. Never strip color codes or tags only once — repeat until the output stops changing, then call `escapeUnclosedTags()`.
> 4. Never call `applyColors(minify = true)` on text that will subsequently be parsed by MiniMessage — removing redundant codes can join adjacent fragments into an active tag.

## Pagination (`Pager` and `PageMeta`)

`Pager<T>` paginates an in-memory collection (`1`-based pages, at least `1` total page even when empty) and implements `Placeholderable`:

```kotlin
import com.xalitoria.util.message.PageMeta
import com.xalitoria.util.message.Pager

val pager = Pager(perPage = 10, currentPage = requestedPage, *entries.toTypedArray())
val items = pager.getPage()              // List<T>
val indexed = pager.getPageIndexed()     // List<Pair<Int, T>> (0-based global index)
val meta = PageMeta.of(pager)
```

For database-backed pagination (where only the total count and current slice are loaded), construct `PageMeta` directly and fill headers/footers with `SafeFiller.fillPage` or `SafeFiller.fillPageExcept`:

```kotlin
val page = PageMeta.of(elements = totalCount, page = requestedPage, perPage = 10)
// Query the database with OFFSET page.offset LIMIT page.perPage
val header = filler.fillPage(
    messages.topHeader,
    page,
    command = "xaliexample top",
    "period" to "week",
)
```

`fillPage` populates these placeholders (and strips quotes, backslashes, `<`, `>`, newlines, `&`, `§`, `{`, `}` from `{command}` so it stays safe inside `<click:run_command:'/{command} {next_page}'>`):

| Placeholder | Meaning |
|---|---|
| `{previous_page}` | `max(currentPage - 1, 1)` |
| `{current_page}` | Clamped current page (`1..lastPage`) |
| `{next_page}` | `min(currentPage + 1, max(lastPage, 1))` |
| `{last_page}` | Total page count (`>= 1`) |
| `{per_page}` | Items per page |
| `{elements}` | Total element count |
| `{command}` | Sanitized command base for clickable page buttons |

## Serializable message models (`com.xalitoria.util.serial.message`)

Three `@Serializable` config models simplify common YAML language-file patterns:

- **`State(true = "true", false = "false")`**: Configurable labels for a boolean flag. `state.get(enabled)` prepends `PASS_COLOR` for `true` and `FAIL_COLOR` for `false` (or returns `null` if that side is `null`).
- **`Recipient(toSender = null, toTarget = null)`** (YAML keys `to-sender`, `to-target`): Two-sided actor/target templates where setting either side to `null` silences it.
  - In `util:common`: `formatSender(vararg args)`, `formatTarget(vararg args)`, `send(sender: Audience?, target: Audience?, format: String.() -> String = { this })`.
  - In `util:paper`: `toSender(sender, target)`, `toTarget(sender, target)`, and `message(sender, target, format)` expand relational `PlayerPlaceholder` tokens (`{sender_*}` and `{target_*}`).
  - In `util:velocity`: `toSender(sender, target)`, `toTarget(sender, target)`, and `message(sender, target, format)` expand `{sender_name}`, `{sender_uuid}`, `{sender_server}`, `{target_name}`, `{target_uuid}`, and `{target_server}` (with usernames made `verbatim()`).
- **`StringList(element, header, footer)`**: Paged list template. `setPlaceholders(pager, prefix = "")` renders `header`, each item line (filling `{index}`, `{line}`, pager metadata, and any element implementing `Placeholderable`), and `footer`.

## Color library (`com.xalitoria.util.color`)

`com.xalitoria:color` (Java 8, no server dependency) converts, strips, mixes, and minifies Minecraft color syntax. See also the [Color README](https://github.com/Xalitoria/xali-util/blob/main/color/README.md).

### Supported formats

| Format | Example | Notes |
|---|---|---|
| Legacy color & decoration | `&c`, `&l`, `&r` | Colors `0-9a-f`, decorations `k-o` and `r`. |
| Hex codes | `&#RRGGBB`, `&#RGB` | 6-digit or 3-digit shorthand. |
| Bukkit hex codes | `&x&R&R&G&G&B&B`, `&x&R&G&B` | Long and short forms. |
| Mojang section codes | `§c`, `§l`, `§x§R§R§G§G§B§B` | Client wire format. |
| Shadow code patterns | `^c`, `^#RRGGBB`, `^x^R...` | Exposed regexes in `Regex.kt` (`codeShadowRegex`, `hexShadowRegex`, `bukkitShadowRegex`). |
| Named & template colors | `{#name}`, `{#RRGGBB}`, `{#RGB}` | Backed by the `NamedColor` table (1,600+ CMI color names, case- and underscore-insensitive). |
| CMI gradients | `{#a0a>}text{#fff<}` | Multi-stop gradients use `{#color<>}` separators (`expandCmiGradientSeparators()`). |

### Extension functions

All conversion and stripping extensions work on `String`, `Iterable<String>`, and `Array<String>`:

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

val plain = "{#a0a>}Xali{#fff<} &cText".stripCmiGradients().stripColors()
// "Xali Text"

val blended = "Hello".gradient(Color["#aa00aa"]!!, Color["#ffffff"]!!)
val ansi = "&aReady &#55ffffnow".codesToAnsi()
```

> [!TIP]
> `component...` functions reset prior decorations using `CLEAR` (`<!obf><!b><!st><!u><!i>`) rather than `<reset>`. Using `<reset>` would prematurely close surrounding `<click>` or `<hover>` tags; `&r` emits `<!obf><!b><!st><!u><!i><white>` for the same reason. Explicit MiniMessage `<reset>` tags in your input remain untouched.

### Color types (`Color`, `CodedColor`, `NamedColor`, `AnsiColor`)

- **`Color(red, green, blue, strict = false)`** / **`Color(rgb, strict = false)`**: 24-bit RGB color implementing `AnsiColor`.
  - Lookup: `Color["#00ff88"]`, `Color["0f8"]`, `Color["crimson"]`, `Color.mojang("§x§0§0§f§f§8§8")`, `javaAwtColor.xColor`.
  - Blending: `interpolate(mixTo, factor)` (linear RGB), `mixbox(mixTo, factor)` (perceptual Mixbox pigment mixing — used by `gradient`), `interpolateToList(color, steps)`, `distance(color)`.
  - Formatting: `toString()` (`RRGGBB`), `hexMojang()`, `hexBukkit()`, `hexMinify()`, `ansiFg`, `ansiBg`, `javaColor`.
- **`CodedColor`**: The 16 legacy colors (`BLACK`..`WHITE` plus `RESET` and aliases like `GREY`, `MAGENTA`, `PURPLE`). Lookup via `CodedColor['a']`, `CodedColor["gold"]`, and `CodedColor.nearest(color)`.
- **`NamedColor`**: Large enum of CMI named colors implementing `AnsiColor`. Lookup via `NamedColor["dark_blue"]` / `NamedColor["darkblue"]` and `NamedColor.nearest(color)`.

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

From **Java**, reach any resolver singleton through `.INSTANCE` (Kotlin cannot place `@JvmStatic` on overridden methods):

```java
import com.xalitoria.util.color.resolver.AllColorResolver;
import com.xalitoria.util.color.resolver.HexColorResolver;
import com.xalitoria.util.color.resolver.TemplateGradientResolver;

String mini = AllColorResolver.INSTANCE.component("&lBold &#00ff88green");
String legacyHex = HexColorResolver.INSTANCE.legacy("&#ff5555Alert");
String stripped = AllColorResolver.INSTANCE.strip(
    TemplateGradientResolver.INSTANCE.strip("{#a0a>}Xali{#fff<} &aOK")
);
```

## See also

- [Config and Data](Config-and-Data) — `YamlFile` for loading message files and `TimeWords`.
- [Platform and Scheduling](Platform-and-Scheduling) — Paper's built-in `{player_*}`, `{world_*}`, and `{time_*}` placeholders.
- [Troubleshooting](Troubleshooting) — injection hazards and why `applyColors(minify = true)` is unsafe before MiniMessage parsing.
