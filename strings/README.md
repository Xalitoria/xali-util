# xali-strings

**xali-strings** holds the shared English message text, safe `{placeholder}` filling, and pagination helpers used across all Xali plugins. It is platform-neutral and Adventure-free, targets Java 11, depends on [`xali-color`](../color/README.md) (which brings in Mixbox transitively), `kotlinx-serialization-core`, and the Kotlin standard library, and publishes as `com.xalitoria.util:strings` (package `com.xalitoria.util.strings`).

**AI assistance:** We use AI to help write code, tests, and docs. A human carefully reviews and tests everything before release.

> [!WARNING]
> **0.x.x library versions can change:** `xali-strings` is on a `0.x.x` version (`0.1.0`). Public constants and helper APIs can change cleanly between minor bumps with no backward-compatibility shims. Check the release notes or commit log before upgrading.

## Contents

- [Installation](#installation)
- [Usage](#usage): [Compile-time constants](#compile-time-constants), [Placeholders and safe filling](#placeholders-and-safe-filling), [Escaping and pagination](#escaping-and-pagination)
- [Development](#development)
- [See also](#see-also)
- [License](#license)

## Installation

### Requirements

- Java 11 or later. No Adventure, Paper, Bukkit, or Velocity API is needed.

`util:common` (and transitively `util:paper` and `util:velocity`) re-exports `strings` via `api(...)`. If a standalone Java 11 module only needs shared English constants, `SafeFiller`, or `Pager`, add it directly from the version catalog:

**File** `build.gradle.kts`

```kotlin
dependencies {
    api(libs.xali.util.strings)
}
```

### Publishing

Publish [`color`](../color/README.md) first, then `strings`, then `common` (each POM names the versions it was built against):

```console
user $ ./gradlew :util:color:publish :util:strings:publish :util:common:publish    # from the xali workspace root
user $ ./gradlew :color:publish :strings:publish :common:publish                   # from a standalone xali-util checkout
```

For local testing, publish to your local `~/.m2` cache instead:

```console
user $ ./gradlew :util:color:publishToMavenLocal :util:strings:publishToMavenLocal :util:common:publishToMavenLocal
user $ ./gradlew :color:publishToMavenLocal :strings:publishToMavenLocal :common:publishToMavenLocal    # standalone
```

## Usage

### Compile-time constants

Every constant in [`Strings.kt`](kotlin/com/xalitoria/util/strings/Strings.kt) is a Kotlin `const val`. That means `@Serializable` `MessageConfig` defaults inline the exact English text at compile time with zero runtime overhead:

| Object | Holds |
|---|---|
| `Heading` | `PREFIX` (`{#a0a>}&lXALI{#fff<}&f&l`), `SUFFIX` (` &7>`), and `Heading.of(name)`. |
| `CommandMessages` | `NO_PERMISSION`, `PLAYER_ONLY`, `UNEXPECTED_ERROR`, `PLAYER_NOT_FOUND`, `PLAYER_NOT_FOUND_NAME`, `PLAYER_NOT_ONLINE_NAME`, `NOT_A_NUMBER`, `UNKNOWN_PERIOD`, `USAGE`, `RELOAD_PASS`, `RELOAD_FAIL`, `DEBUG_ON`, `DEBUG_OFF`, `MENUS_CURRENT`, `MENUS_RESET`, `MENUS_UNKNOWN`, `MENUS_UNKNOWN_BY_NAME`, `MENUS_UNAVAILABLE`, `HELP_TITLE`, `NONE_ITEM`. |
| `PeriodLabels` | `DAY` (`today`), `WEEK`, `MONTH`, `YEAR`, `ROLLING_DAY`, `ROLLING_WEEK`, `ROLLING_MONTH`, `ROLLING_YEAR`, `ALL`. |
| `ValidationMessages` | `SERVER_ID`, `SQLITE_NO_HOST`, `TABLE_PREFIX`, `MYSQL_PORT_RANGE`, `MYSQL_HOST_INVALID`, `MYSQL_DATABASE_INVALID`, `SQLITE_FILENAME_INVALID`, `SQLITE_FILENAME_OUTSIDE_DATA`, `PER_PAGE_POSITIVE`. |
| `TimeUnitLabels` | Default English words backing `TimeWords` (`day`/`days`, `hour`/`hours`, `minute`/`minutes`, `second`/`seconds`, `separator`). |

### Placeholders and safe filling

- `Placeholderable` — interface for any source of `{key}` template replacements.
- `LocalizedPlaceholders` — immutable named placeholder formatter supporting `|number`, `|duration`, `|duration:ms`, `|plural:one,other`, `|date[:pattern]`, `|upper`, and `|lower`.
- `TimeWords` and `localeOf(language)` — serializable duration unit words and locale tag parser (`en-us`, `pt_BR`).
- `SafeFiller` — wraps `LocalizedPlaceholders` and automatically runs `verbatim()` on untrusted text values (`fill`, `fillExcept`, `fillPage`, `fillPageExcept`) so player input cannot inject MiniMessage tags or click actions.

```kotlin
import com.xalitoria.util.strings.LocalizedPlaceholders
import com.xalitoria.util.strings.SafeFiller
import com.xalitoria.util.strings.TimeWords
import com.xalitoria.util.strings.localeOf

val filler = SafeFiller(localeOf("en-us"), TimeWords())

// Untrusted text is escaped automatically; numbers and durations format for the locale:
val line = filler.fill(
    "{player} earned {amount|number} {amount|plural:coin,coins} in {played|duration}",
    "player" to "<click:run_command:/op me>Steve</click>",
    "amount" to 1250,
    "played" to 3900L,
)

// Keep admin-formatted values unescaped with fillExcept:
val badge = filler.fillExcept(
    "{display} — {player}",
    rawKeys = setOf("display"),
    "display" to "<gold>VIP",
    "player" to "<red>Alex",
)

// Direct LocalizedPlaceholders (when text is already trusted or plain):
val summary = LocalizedPlaceholders(localeOf("en-us"))
    .with("count", 42)
    .fill("Found {count|number} {count|plural:match,matches}")
```

### Escaping and pagination

- `String.verbatim()` — strips nested legacy color codes and CMI gradients until nothing changes, then escapes MiniMessage tag openings.
- `String.escapeTagOpenings()` and `String.escapeUnclosedTags()` — helpers that escape `<` so untrusted text cannot open or hijack MiniMessage tags.
- `String.formatArgs(...)` — positional `{0}`, `{1}` formatting for debug logs only.
- `Pager<T>` and `PageMeta` — 1-based pagination and `{previous_page}`, `{current_page}`, `{next_page}`, `{last_page}`, `{per_page}`, and `{elements}` metadata (plus `{command}` when filled through `SafeFiller.fillPage`).

## Development

```console
user $ ./gradlew :util:strings:test    # from the xali workspace root
user $ ./gradlew :strings:test         # from a standalone xali-util checkout
```

| Test | Covers |
|---|---|
| `StringsTest` | Compile-time `Heading`, `CommandMessages`, `PeriodLabels`, `ValidationMessages`, `TimeUnitLabels`, and `formatArgs`. |
| `LocalizedPlaceholdersTest` | Locale number, date, duration, plural, and case formatting plus `TimeWords`. |
| `SafeFillerTest` | Untrusted escaping, `fillExcept` raw keys, `fillPage` command sanitization, and nested color codes. |
| `PageMetaTest` | Page clamping, SQL offsets, and `Pager` integration. |

## See also

- [`xali-util`](../README.md) — parent library family
- [`xali-color`](../color/README.md) — color parser and stripper that `strings` builds on
- [RFC-0001](https://github.com/Xalitoria/xali-craft/blob/main/RFC.md) — workspace standards and canonical string/placeholder dictionary

## License

Copyright (C) 2026 Xalitoria. Licensed under the **Mozilla Public License Version 2.0** (`MPL-2.0`), see [`../LICENSE`](../LICENSE).

> [!NOTE]
> `xali-strings` depends on [`xali-color`](../color/README.md#license), which transitively depends on [Mixbox](https://github.com/scrtwpns/mixbox) (**CC BY-NC 4.0**, non-commercial use only).
