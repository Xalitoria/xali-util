# xali-color

Adventure-free Kotlin/Java 8 color parsing and conversion library (`com.xalitoria.util:color:0.4.0`, package `com.xalitoria.util.color`). Converts and strips legacy `&` codes, hex (`&#RRGGBB`, `&#RGB`), Bukkit `&x`, Mojang `§`, named colors, and CMI gradients into plain text, MiniMessage tags, or ANSI terminal colors.

For format tables, functions, resolvers, and Java interop examples, see **[Messages and Colors](../wiki/Messages-and-Colors.md)** and **[Public API](../wiki/Public-API.md)** ([Xalitoria Wiki](https://wiki.xalitoria.com/xali-util/messages-and-colors/)).

> [!WARNING]
> **0.x.x — Early Development:** Public APIs can change cleanly between minor updates without compatibility shims.

## Usage

`util:strings` and `util:common` include `color` transitively. To depend on `color` directly:

```kotlin
dependencies {
    api(libs.xali.util.color) // com.xalitoria.util:color:0.4.0
}
```

## Testing & Local Publishing

From the workspace root (drop `:util` in a standalone `xali-util` checkout):

```console
user $ ./gradlew :util:color:test
user $ ./gradlew :util:color:publishToMavenLocal
```

## License

Copyright (C) 2026 Xalitoria. Licensed under the **Mozilla Public License Version 2.0** (`MPL-2.0`), see [`../LICENSE`](../LICENSE). Uses [Mixbox](https://github.com/scrtwpns/mixbox) (`CC BY-NC 4.0`, non-commercial use) for pigment-based gradient blending.
