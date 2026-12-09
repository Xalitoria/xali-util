# Installation

All seven libraries in **XaliUtil** are published to the Xali Maven repository at `https://maven.xali.host/releases`. Pick the platform library (`paper` or `velocity`) for a server or proxy plugin, `common` for platform-independent modules, and add `link`, `database`, or `redis` only where needed.

## Artifact coordinates

| Module | Group | Artifact | Version | Catalog Alias | Transitive Xali Deps |
|---|---|---|---|---|---|
| `color` | `com.xalitoria` | `color` | `0.3.3` | `libs.xalicraft.color` | *(none)* |
| `common` | `com.xalitoria.util` | `common` | `0.12.0` | `libs.xalicraft.util.common` | `com.xalitoria:color` |
| `paper` | `com.xalitoria.util` | `paper` | `0.12.0` | `libs.xalicraft.util.paper` | `com.xalitoria.util:common`, `com.xalitoria:color` |
| `velocity` | `com.xalitoria.util` | `velocity` | `0.12.0` | `libs.xalicraft.util.velocity` | `com.xalitoria.util:common`, `com.xalitoria:color` |
| `link` | `com.xalitoria` | `link` | `0.1.2` | `libs.xalicraft.link` | *(none)* |
| `database` | `com.xalitoria` | `database` | `0.2.5` | `libs.xalicraft.database` | `com.xalitoria.util:common`, `com.xalitoria:color` |
| `redis` | `com.xalitoria` | `redis` | `0.1.2` | `libs.xalicraft.redis` | *(none)* |

### Transitive runtime libraries

Each artifact declares its runtime dependencies as `api` so dependency loaders download them automatically:

- **`color`**: Mixbox (`com.scrtwpns:mixbox`), Adventure (`adventure-api`, `adventure-extra-kotlin`, `adventure-nbt`, `adventure-text-minimessage`, and Gson/Legacy/Plain serializers).
- **`common`**: `color`, `kotlinx-coroutines-core`, `kotlinx-serialization-core`, `kotlinx-serialization-json`, `kotlinx-datetime`, `kaml`, and the Adventure bundle.
- **`paper`**: `common` (`paper-api` is `compileOnly` and supplied by the server).
- **`velocity`**: `common` (`velocity-api` is `compileOnly` and supplied by the proxy).
- **`link`**: JDK and Kotlin standard library only.
- **`database`**: `common`, Exposed (`exposed-core`, `exposed-jdbc`, `exposed-migration-jdbc`), HikariCP, and the SQLite, MariaDB, and MySQL JDBC drivers.
- **`redis`**: Jedis (`redis.clients:jedis`), `kaml`, and `kotlinx-serialization-json`.

## Gradle (Kotlin DSL)

### External projects

```kotlin
repositories {
    maven("https://maven.xali.host/releases") {
        content {
            includeGroup("com.xalitoria")
            includeGroup("com.xalitoria.util")
        }
    }
    mavenCentral()
}

dependencies {
    // Paper / Folia plugin
    api("com.xalitoria.util:paper:0.12.0")

    // Velocity proxy plugin
    // api("com.xalitoria.util:velocity:0.12.0")

    // Shared / platform-independent module
    // compileOnly("com.xalitoria.util:common:0.12.0")

    // Optional siblings
    api("com.xalitoria:database:0.2.5")
    api("com.xalitoria:link:0.1.2")
    api("com.xalitoria:redis:0.1.2")
}
```

### Inside the Xali workspace (`xali-gradle`)

Xali modules use the shared version catalog (`xali-gradle/libs.versions.toml`) and the `mc.xalitoria.minecraft` + `mc.xalitoria.conventions` Gradle plugins:

```kotlin
// Paper plugin
dependencies {
    api(libs.xalicraft.util.paper)
    api(libs.xalicraft.database)
    api(libs.xalicraft.link)
}
```

```kotlin
// Velocity plugin
dependencies {
    api(libs.xalicraft.util.velocity)
    api(libs.xalicraft.link)
    api(libs.xalicraft.redis)
}
```

```kotlin
// Platform-independent common submodule (bundled into paper & velocity jars)
dependencies {
    compileOnly(libs.xalicraft.util.common)
    compileOnly(libs.xalicraft.link)
}
```

```kotlin
// Standalone color-only consumer
dependencies {
    api(libs.xalicraft.color)
}
```

## Maven

```xml
<repositories>
    <repository>
        <id>xalitoria-releases</id>
        <url>https://maven.xali.host/releases</url>
    </repository>
</repositories>

<dependencies>
    <!-- Paper / Folia plugin -->
    <dependency>
        <groupId>com.xalitoria.util</groupId>
        <artifactId>paper</artifactId>
        <version>0.12.0</version>
    </dependency>

    <!-- Optional siblings -->
    <dependency>
        <groupId>com.xalitoria</groupId>
        <artifactId>database</artifactId>
        <version>0.2.5</version>
    </dependency>
    <dependency>
        <groupId>com.xalitoria</groupId>
        <artifactId>link</artifactId>
        <version>0.1.2</version>
    </dependency>
    <dependency>
        <groupId>com.xalitoria</groupId>
        <artifactId>redis</artifactId>
        <version>0.1.2</version>
    </dependency>
</dependencies>
```

## Runtime loading (`api` vs. shading)

Paper plugins (via Paper's `PluginLoader`) and Velocity plugins built with `mc.xalitoria.minecraft` resolve dependencies declared with `api(...)` at server startup instead of shading them into the plugin jar:

| Configuration | Where the dependency goes | When to use |
|---|---|---|
| `api(...)` | Written to the plugin's runtime library list and downloaded into `libraries/` on server start; kept out of the shaded jar. | Published Maven libraries (`util:paper`, `util:velocity`, `database`, `redis`, `link`, `color`). |
| `implementation(...)` | Shaded into the plugin jar. | Local project dependencies (such as your own `:common` submodule) or libraries that must be bundled. |
| `compileOnly(...)` | Compile classpath only; neither downloaded nor shaded. | Platform APIs (`paper-api`, `velocity-api`), optional soft dependencies, and `util:common` inside a shared `:common` submodule whose parent plugin provides `util:paper` or `util:velocity` via `api(...)`. |

> [!TIP]
> If you build a plugin **without** `mc.xalitoria.minecraft`, either register `com.xalitoria.util:paper` (and `https://maven.xali.host/releases`) in your Paper `PluginLoader` / `libraries` configuration, or declare it with `implementation(...)` and shade it into your plugin jar.

## Building and testing locally

Run all unit tests across the seven libraries from the workspace root:

```console
user $ ./gradlew :util:test
```

To test unpublished changes against another local project, install the artifacts into your local Maven repository (`~/.m2`):

```console
user $ ./gradlew publishToMavenLocal
```

> [!NOTE]
> Inside the full Xali multi-repo workspace, plugins compile and test directly against the checked-out `util` subprojects via project substitution. Standalone repository checkouts resolve published versions from `https://maven.xali.host/releases` (falling back to `mavenLocal()`).

## Publishing order

Because downstream POM files record the exact versions they were built against, publish in dependency order:

1. **`color`** (`com.xalitoria:color`) — no Xali dependencies; `common` depends on it.
2. **`common`** (`com.xalitoria.util:common`) — `paper`, `velocity`, and `database` depend on it.
3. **`paper`**, **`velocity`**, **`database`** — depend on `common`.
4. **`link`** and **`redis`** — no Xali dependencies; can be published at any time.

```console
user $ ./gradlew :util:color:publish :util:common:publish :util:paper:publish :util:velocity:publish :util:link:publish :util:database:publish :util:redis:publish
```

Credentials are read from environment variables `MAVEN_USER` and `MAVEN_TOKEN`, or Gradle properties `maven.user` and `maven.token`.

> [!WARNING]
> `https://maven.xali.host/releases` allows overwrites, and Minecraft servers cache downloaded artifacts locally under `libraries/`. Never overwrite a published version to ship a fix — bump the version in `build.gradle.kts`, publish the new release, and update the version catalog (`xali-gradle/libs.versions.toml`).

## Next steps

- [Messages and Colors](Messages-and-Colors) — messaging helpers, `SafeFiller`, and `com.xalitoria.util.color`.
- [Public API](Public-API) — copy-pasteable cookbook covering all seven modules.
