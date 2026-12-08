# xali-color

**xali-color** is a small library that converts and strips Minecraft color formats in text: legacy `&` codes, hex
colors, Bukkit and Mojang section-sign codes, CMI gradients and named colors. Its output is plain text or MiniMessage
tags, so it can sit in front of any Adventure serializer, and it can produce ANSI escapes for the console. It has no
server dependency, is published as `com.xalitoria:color` and targets Java 8. It lives in the [`util`](../README.md) repository, with
[`link`](../README.md#link-signed-plugin-messages) and [`database`](../README.md#database-opening-a-plugins-database), and its package is
`com.xalitoria.util.color`.

## Contents

- [Installation](#installation)
- [Usage](#usage): [Formats](#formats), [Functions](#functions), [Resolvers](#resolvers)
- [Development](#development)
- [See also](#see-also)

## Installation

### Requirements

Java 8 or later. The library depends on Mixbox (color mixing) and Adventure; neither needs a server.

[`util`](../README.md) builds on `color`: its pom names the `color` version it was built against, and the plugins reach `color` through
`util`. A module that needs only the colors names it by coordinates (`libs.xalicraft.color` in `xali-gradle/libs.versions.toml`).

**File** `build.gradle.kts`

```kotlin
dependencies {
    api(libs.xalicraft.color)
}
```

### Publishing

```console
user $ ./gradlew :util:color:publish
```

The artifact goes to `https://maven.xali.host/releases`. The credentials are read from the environment variables
`MAVEN_USER` and `MAVEN_TOKEN`, or the Gradle properties `maven.user` and `maven.token`.
`./gradlew :util:color:publishToMavenLocal` publishes to the local Maven repository to try a change.

> [!NOTE]
> The catalog (`xalicraft-color` in `xali-gradle/libs.versions.toml`) names the version that is published. After a release,
> raise it. `util` compiles against the `color` of its own repository, whatever the catalog says.

## Usage

The functions are extensions on `String` (and, for the ones that build text, on collections of strings), in the package
`com.xalitoria.util.color`.

### Formats

| Format | Example | Notes |
|---|---|---|
| Color and decoration codes | `&c`, `&l`, `&r` | Colors `0-9a-f`, decorations `k-o` and `r`. |
| Hex codes | `&#RRGGBB`, `&#RGB` | |
| Bukkit hex codes | `&x&R&R&G&G&B&B` | Also the short form `&x&R&G&B`. |
| Mojang codes | the same with `§` | What the client receives. |
| Shadow codes | `^c`, `^#RRGGBB` | The same forms with `^` for the shadow color. |
| Named colors | `{#name}`, `{#RRGGBB}` | `NamedColor` has the names. |
| CMI gradients | `{#a0a>}text{#fff<}` | A start color, the text, and an end color. `{#color<>}` splits a gradient. |

### Functions

| Prefix | What it does |
|---|---|
| `strip...` | Removes a format: `stripColors`, `stripColorCodes`, `stripDecorCodes`, `stripHexCodes`, `stripBukkitCodes`, `stripBukkitHexCodes`, `stripMojangCodes`, `stripNamedColors`, `stripCmiGradients`, `stripStyling` and `stripMatching`. |
| `apply...` | Turns a format into Mojang codes: `applyColors`, `applyColorCodes`, `applyDecorCodes`, `applyHexCodes`, `applyBukkitColors`, `applyNamedColors`, `applyCmiGradients` and `applyColorsAndDecor`. Run `applyCmiGradients` first: stripping does not remove gradient codes. |
| `component...` | Turns a format into MiniMessage tags: `componentColors`, `componentColorCodes`, `componentDecorCodes`, `componentHexCodes`, `componentBukkitCodes`, `componentNamedColors` and `componentCmiGradients`. |
| others | `gradient(start, end)`, `minifyColors`, `unescapeGradients`, `expandCmiGradientSeparators` and `codesToAnsi`. |

```kotlin
"&lBold &cred &#00ff88green".componentColors()
// <b>Bold <!obf><!b><!st><!u><!i><red>red <!obf><!b><!st><!u><!i><color:#00FF88>green

"&cRed &lbold".stripColors()
// Red bold
```

A color ends the decorations before it, as in legacy chat, with negations (`<!b>` and so on) rather than `<reset>`:
`<reset>` closes every open tag, so `<click:...>&b&lText &9&lMore</click>` would lose its click and print `</click>`.
`&r` and `§r` do the same (`<!obf><!b><!st><!u><!i><white>`), so a trailing reset from a nickname or placeholder inside
`<hover>` or `<click>` keeps those tags open; an explicit MiniMessage `<reset>` stays `<reset>`. A CMI gradient comes
out as one color tag per character.

### Resolvers

Each format has a resolver in `com.xalitoria.util.color.resolver`, an `object` that knows three modes of one format:
`legacy` (to `§` codes), `component` (to MiniMessage tags) and `strip`. A mode a resolver does not override returns the
text. Each takes a `String`, a collection of strings or an array. The functions above are `inline` calls of them, so
`"&#ff0000x".applyHexCodes()` is `HexColorResolver.legacy("&#ff0000x")`.

| Resolver | Format |
|---|---|
| `BukkitCodeResolver`, `BukkitDecorResolver` | `&c`, `&l` |
| `HexColorResolver` | `&#RRGGBB` |
| `BukkitColorResolver` | `&x&R&R&G&G&B&B` |
| `MojangCodeResolver` | `§c`, `§x§R§R§G§G§B§B` |
| `TemplateColorResolver` | `{#name}` |
| `TemplateGradientResolver` | `{#a>}text{#b<}` |
| `AllColorResolver` | All of them, in the order that works: what `applyColors`, `componentColors` and `stripColors` do |

From Java, an `object` is reached through `INSTANCE`: `HexColorResolver.INSTANCE.legacy("&#ff0000x")`. Kotlin does not
allow `@JvmStatic` on an override, which is what each mode is.

A MiniMessage tag in the input (`<bold>`, `<click:...>`) is left as it is, and an escaped `\<` counts as one character.

The colors themselves are `Color` (an RGB value that can be mixed with another through Mixbox, with ANSI output), `CodedColor`
(the sixteen legacy colors, with aliases such as `GREY` for `GRAY`) and `NamedColor` (an enum of named colors).

## Development

Sources are under `util/color/kotlin/com/xalitoria/util/color` (the functions, `Color`, `CodedColor` and `NamedColor` at the top,
the resolvers in `resolver/`), tests under `util/color/test`.

```console
user $ ./gradlew :util:color:test
```

| Test | Covers |
|---|---|
| `Common` | Every conversion, minifying and deduplicating codes, CMI gradients with typos and formats, and tags and newlines inside a gradient. |
| `Benchmark` | A timing run over random strings. It prints its results and asserts nothing. |

`color` targets Java 8, so avoid APIs newer than that. `NamedColor.kt` is a large table of names; add a name there
rather than in callers.

**Changing a conversion**

1. Change the resolver of the format, not the extension function that calls it.
2. Run `:color:test`. A golden test pins what every conversion does, so a failure shows what changed in the output.
   Update the expected text only when the change is meant, and say so in the commit message: plugins see it at the next
   release.
3. Document a new format in [Formats](#formats), and release `color` before `util`, see [Releasing](../README.md#releasing).

## See also

- [util](../util/README.md) — builds on `color` for messages
- [XaliChat](../chat/README.md#formatting-syntax) — the syntax as players see it
- [Root README](../README.md#releasing) — publishing and pins

## External resources

- [MiniMessage format](https://docs.advntr.dev/minimessage/format.html) — the tags the `component...` functions write
- [Mixbox](https://github.com/scrtwpns/mixbox) — the pigment mixing behind `Color`
