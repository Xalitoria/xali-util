# xali-color

**xali-color** is a small Kotlin library that converts and strips Minecraft color codes in text: legacy `&` codes, hex colors, Bukkit and Mojang section-sign codes, CMI-style `{#start>}...{#end<}` gradients, and named colors. It outputs plain text, MiniMessage tags for Adventure, or ANSI color codes for terminal logs.

It needs no Minecraft server or Adventure library, targets Java 8, and is published as `com.xalitoria.util:color` (package `com.xalitoria.util.color`). It lives inside the [`xali-util`](../README.md) repository alongside the other seven `util` libraries (`strings`, `common`, `paper`, `velocity`, `link`, `database`, and `redis`).

**AI assistance:** We use AI to help write code, tests, and docs. A human carefully reviews and tests everything before release.

> [!WARNING]
> **0.x.x library versions can change:** `xali-color` is on a `0.x.x` version (`0.4.0`). Public APIs and output details can change cleanly between minor bumps with no backward-compatibility shims. Check the release notes or commit log before upgrading.

## Contents

- [Installation](#installation)
- [Usage](#usage): [Formats](#formats), [Functions](#functions), [Resolvers](#resolvers)
- [Development](#development)
- [See also](#see-also)
- [External resources](#external-resources)
- [License](#license)

## Installation

### Requirements

Java 8 or later. `xali-color` depends only on [Mixbox](https://github.com/scrtwpns/mixbox) (for smooth pigment-style color mixing) and the Kotlin standard library. It does not need Paper, Velocity, or Adventure.

[`strings`](../strings/README.md) and [`util:common`](../README.md) build on `color`, so plugins normally get `color` automatically through `util`. If a module needs only color parsing, add it directly from the version catalog (`libs.xali.util.color` in `xali-gradle/libs.versions.toml`):

**File** `build.gradle.kts`

```kotlin
dependencies {
    api(libs.xali.util.color)
}
```

### Publishing

Run from the workspace root (`xali/`):

```console
user $ ./gradlew :util:color:publish
```

From a standalone `xali-util` checkout, drop the `:util` prefix (`./gradlew :color:publish`).

Artifacts upload to `https://maven.xali.host/releases` using `MAVEN_USER` and `MAVEN_TOKEN` (or Gradle properties `maven.user` and `maven.token`). For local testing, run `./gradlew :util:color:publishToMavenLocal` (or `./gradlew :color:publishToMavenLocal` standalone).

> [!NOTE]
> The catalog entry (`xali-util-color` in `xali-gradle/libs.versions.toml`) pins the latest published version. Raise it after releasing `color`. Inside `xali-util`, sibling modules always compile against the local `color` subproject regardless of the catalog pin.

## Usage

All helper functions are extensions on `String` (plus collections and arrays of strings) in `com.xalitoria.util.color`.

### Formats

| Format | Example | Notes |
|---|---|---|
| Color and decoration codes | `&c`, `&l`, `&r` | Colors `0-9a-f`, decorations `k-o`, and reset `r`. |
| Hex codes | `&#RRGGBB`, `&#RGB` | Standard 6-digit and short 3-digit hex. |
| Bukkit hex codes | `&x&R&R&G&G&B&B` | Also accepts the short form `&x&R&G&B`. |
| Mojang codes | `§c`, `§x§R§R§G§G§B§B` | The section-sign format the Minecraft client reads. |
| Named colors | `{#name}`, `{#RRGGBB}` | Built-in names live in `NamedColor`. |
| CMI gradients | `{#a0a>}text{#fff<}` | Start color, text, and end color; `{#color<>}` adds a middle stop. |

(`Regex.kt` also defines `^` shadow-code regex constants — `codeShadowRegex`, `bukkitShadowRegex`, and `hexShadowRegex` — as building blocks, though `applyColors`, `componentColors`, and `stripColors` do not process `^` shadow codes.)

### Functions

| Prefix | What it does |
|---|---|
| `strip...` | Removes formatting: `stripColors`, `stripColorCodes`, `stripDecorCodes`, `stripHexCodes`, `stripBukkitCodes`, `stripBukkitHexCodes`, `stripMojangCodes`, `stripNamedColors`, `stripCmiGradients`, `stripStyling`, and `stripMatching`. |
| `apply...` | Turns formatting into Mojang `§` codes: `applyColors`, `applyColorCodes`, `applyDecorCodes`, `applyHexCodes`, `applyBukkitColors`, `applyNamedColors`, `applyCmiGradients`, and `applyColorsAndDecor`. |
| `component...` | Turns formatting into MiniMessage tags: `componentColors`, `componentColorCodes`, `componentDecorCodes`, `componentHexCodes`, `componentBukkitCodes`, `componentNamedColors`, and `componentCmiGradients`. |
| Other helpers | `gradient(start, end)`, `minifyColors`, `unescapeGradients`, `expandCmiGradientSeparators`, and `codesToAnsi`. |

**Important note about CMI gradients:** `stripColors()` removes named colors, hex codes, Bukkit codes, and Mojang `§` codes, **but leaves CMI gradient tags (`{#a0a>}...{#fff<}`) alone**. To strip gradients too, call `stripCmiGradients()` before `stripColors()` (or call `applyCmiGradients().stripColors()`, which expands gradients into codes first and then removes them). Likewise, call `applyCmiGradients()` before `minifyColors()` if you call `minifyColors()` directly (`applyColors()` already applies gradients first).

```kotlin
"&lBold &cred &#00ff88green".componentColors()
// <b>Bold <!obf><!b><!st><!u><!i><red>red <!obf><!b><!st><!u><!i><color:#00FF88>green

"&cRed &lbold".stripColors()
// Red bold
```

Just like legacy Minecraft chat, a new color clears earlier decorations using negation tags (`<!b>`, `<!i>`, and so on) instead of `<reset>`. Because `<reset>` closes every open tag, using it inside `<click:...>&b&lText &9&lMore</click>` would break the click action and print `</click>`. `&r` and `§r` do the same (`<!obf><!b><!st><!u><!i><white>`), keeping surrounding `<hover>` and `<click>` tags alive while leaving an explicit MiniMessage `<reset>` untouched. A CMI gradient expands into one color tag per character.

### Resolvers

Each format has a resolver `object` in `com.xalitoria.util.color.resolver` with three modes: `legacy` (to `§` codes), `component` (to MiniMessage tags), and `strip`. Any mode a resolver does not override returns the input unchanged. The extension functions above are `inline` wrappers around these resolvers, so `"&#ff0000x".applyHexCodes()` calls `HexColorResolver.legacy("&#ff0000x")`.

| Resolver | Format |
|---|---|
| `BukkitCodeResolver`, `BukkitDecorResolver` | `&c`, `&l` |
| `HexColorResolver` | `&#RRGGBB` |
| `BukkitColorResolver` | `&x&R&R&G&G&B&B` |
| `MojangCodeResolver` | `§c`, `§x§R§R§G§G§B§B` |
| `TemplateColorResolver` | `{#name}` |
| `TemplateGradientResolver` | `{#a>}text{#b<}` |
| `AllColorResolver` | All formats in the right order (backs `applyColors`, `componentColors`, and `stripColors`). |

From Java, access a Kotlin `object` through `.INSTANCE` (for example, `HexColorResolver.INSTANCE.legacy("&#ff0000x")`), because Kotlin does not allow `@JvmStatic` on overridden methods.

Existing MiniMessage tags in the input (`<bold>`, `<click:...>`) stay untouched, and an escaped `\<` counts as one character.

The color value types are `Color` (an RGB value that mixes smoothly via Mixbox and prints ANSI escapes), `CodedColor` (the 16 legacy colors, with aliases such as `GREY` for `GRAY`), and `NamedColor` (the enum of named colors).

## Development

Sources live under `util/color/kotlin/com/xalitoria/util/color` (top-level helpers, `Color`, `CodedColor`, and `NamedColor`, plus resolvers in `resolver/`). Tests live under `util/color/test`.

```console
user $ ./gradlew :util:color:test    # from the xali workspace root
user $ ./gradlew :color:test         # from a standalone xali-util checkout
```

| Test | Covers |
|---|---|
| `Common` | Legacy, hex, and named conversions, minifying and deduplicating codes, CMI gradients with typos/formats, and tags or newlines inside gradients. |
| `Component` | MiniMessage `componentColors()` output, decoration negation instead of `<reset>`, and preserving open `<click>`/`<hover>` tags. |
| `Golden` | Golden snapshot (`test/golden.txt`) pinning every conversion mode so refactors never silently alter output (`XALI_GOLDEN=update` refreshes it intentionally). |
| `Resolvers` | Verifies extension functions delegate directly to each resolver `object` and tests `String`, collection, and array overloads. |
| `Benchmark` | Timing run over random strings (prints metrics without assertions). |

`color` targets Java 8, so never use Java 9+ APIs here. `NamedColor.kt` holds the canonical table of color names — add new names there instead of inside callers.

**Changing a conversion**

1. Edit the format's resolver rather than the extension function wrapping it.
2. Run `./gradlew :util:color:test` (or `./gradlew :color:test` standalone). `Golden` fails whenever output changes so you can review the diff carefully. Update `test/golden.txt` (`XALI_GOLDEN=update`) only when the change is intentional, and note it in the commit message.
3. Document any new syntax in [Formats](#formats), and release `color` before `strings` and `common` — see [Publishing](../README.md#publishing).

## See also

- [`xali-util`](../README.md) — parent library family that builds on `color`
- [`xali-strings`](../strings/README.md) — compile-time constants and safe placeholder filling
- [XaliChat formatting syntax](https://github.com/Xalitoria/xali-chat#formatting-syntax) — how players write these codes in chat
- [Publishing](../README.md#publishing) — release order and catalog pins

## External resources

- [MiniMessage format](https://docs.advntr.dev/minimessage/format.html) — the tag format written by `component...`
- [Mixbox](https://github.com/scrtwpns/mixbox) — the pigment-mixing library behind `Color`

## License

Copyright (C) 2026 Xalitoria. Xalitoria's code in `xali-color` is licensed under the **Mozilla Public License Version 2.0** (`MPL-2.0`), see [`../LICENSE`](../LICENSE).

> [!NOTE]
> `xali-color` depends on [Mixbox](https://scrtwpns.com/mixbox/) (`com.scrtwpns:mixbox`), which is licensed under **CC BY-NC 4.0** (non-commercial use only). Commercial users must replace the Mixbox dependency or obtain a commercial license from Secret Weapons.
