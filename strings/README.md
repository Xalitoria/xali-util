# xali-strings

Adventure-free Kotlin/Java 11 library (`com.xalitoria.util:strings:0.1.0`, package `com.xalitoria.util.strings`) holding compile-time English message constants (`Heading`, `CommandMessages`, `PeriodLabels`, `ValidationMessages`, `TimeUnitLabels`), `SafeFiller` / `LocalizedPlaceholders`, `TimeWords`, `Pager` / `PageMeta`, and `verbatim()` escaping.

For full usage and API reference, see **[Messages and Colors](../wiki/Messages-and-Colors.md)** and **[Public API](../wiki/Public-API.md)** ([Xalitoria Wiki](https://wiki.xalitoria.com/xali-util/messages-and-colors/)).

> [!WARNING]
> **0.x.x — Early Development:** Public constants and APIs can change cleanly between minor updates without compatibility shims.

## Usage

`util:common` re-exports `strings` transitively. To depend on `strings` directly:

```kotlin
dependencies {
    api(libs.xali.util.strings) // com.xalitoria.util:strings:0.1.0
}
```

## Testing & Local Publishing

Publish `color` before `strings` (from the workspace root; drop `:util` standalone):

```console
user $ ./gradlew :util:strings:test
user $ ./gradlew :util:color:publishToMavenLocal :util:strings:publishToMavenLocal
```

## License

Copyright (C) 2026 Xalitoria. Licensed under the **Mozilla Public License Version 2.0** (`MPL-2.0`), see [`../LICENSE`](../LICENSE). Depends transitively on `xali-color` (which uses [Mixbox](https://github.com/scrtwpns/mixbox), `CC BY-NC 4.0`, non-commercial use).
