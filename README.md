# XaliUtil

**XaliUtil** is a collection of eight shared Kotlin and Java libraries under `com.xalitoria.util`. They provide chat colors, safe placeholders, Adventure messaging, YAML config helpers, Folia-safe scheduling, signed Velocity frames, Hikari/Exposed SQL helpers, and auto-reconnecting Redis utilities.

**AI assistance:** We use AI to help write code, tests, and docs. A human carefully reviews and tests everything before release.

> [!WARNING]
> **0.x.x — Early Development:** All `util` artifacts are on `0.x.x` versions and break cleanly on minor bumps with no backward-compatibility shims. Always pin exact versions and check the release notes or commit log before updating.

## Documentation

Read the full guides on the **[Xalitoria Wiki](https://wiki.xalitoria.com/xali-util/)**, or browse the Markdown sources in [`wiki/`](wiki/):

- [Home](wiki/Home.md) — module overview and dependency graph
- [Installation](wiki/Installation.md) — Gradle/Maven coordinates and version targets
- [Messages and Colors](wiki/Messages-and-Colors.md) — color parsing, `SafeFiller`, `verbatim()`, and messaging helpers
- [Config and Data](wiki/Config-and-Data.md) — `YamlFile`, `DatabaseConfig`, `Databases`, `RedisLink`, and `Period`
- [Platform and Scheduling](wiki/Platform-and-Scheduling.md) — Folia-safe Paper tasks, Brigadier helpers, Velocity, and `SignedFrames`
- [Public API](wiki/Public-API.md) — package and class reference
- [Troubleshooting](wiki/Troubleshooting.md) — common pitfalls and Java interop notes

## Modules

| Artifact (`com.xalitoria.util:*`) | Version | Java | Summary |
|---|---|---|---|
| [`color`](color/README.md) | `0.4.0` | 8 | Adventure-free legacy, hex, gradient, and Mixbox color resolvers |
| [`strings`](strings/README.md) | `0.1.0` | 11 | Adventure-free constants, `SafeFiller`, `TimeWords`, `Pager`, `verbatim()` |
| `common` | `0.13.0` | 11 | Re-exports `color`/`strings`; Adventure messaging, `YamlFile`, `Period`, `OfflineCache` |
| `paper` | `0.13.0` | 11 | Folia-safe schedulers, Paper-Brigadier command helpers, forwarding-secret reader |
| `velocity` | `0.13.0` | 17 | Velocity plugin-message helpers and scheduler utilities |
| `link` | `0.2.0` | 11 | JDK-only HMAC-SHA256 `SignedFrames` (replay-checked plugin-message framing) |
| `database` | `0.2.6` | 17 | HikariCP + Exposed pool setup, `DatabaseConfig`, migrations, and transactions |
| `redis` | `0.1.3` | 17 | Jedis auto-reconnecting `RedisLink` pub/sub and `VersionedHash` |

## Building & Testing

From the workspace root (see [`../README.md`](../README.md)):

```console
user $ scripts/xali test util
```

## License

Copyright (C) 2026 Xalitoria. Licensed under the **Mozilla Public License Version 2.0** (`MPL-2.0`), see [`LICENSE`](LICENSE). `color` uses [Mixbox](https://github.com/scrtwpns/mixbox) (`CC BY-NC 4.0`, non-commercial use) for pigment-based gradient blending.
