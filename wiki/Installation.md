# Installation

All seven **XaliUtil** artifacts are published to `https://maven.xali.host/releases`. Depend on one platform artifact (`paper`, `velocity`, or `common`) and add `database`, `link`, `redis`, or standalone `color` only where needed.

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

Each artifact declares its runtime libraries as `api` so Paper and Velocity library loaders download them automatically:

- **`color`**: Mixbox (`com.scrtwpns:mixbox`), Adventure (`adventure-api`, `adventure-extra-kotlin`, `adventure-nbt`, `adventure-text-minimessage`, Gson/Legacy/Plain serializers).
- **`common`**: `color`, `kotlinx-coroutines-core`, `kotlinx-serialization-core`, `kotlinx-serialization-json`, `kotlinx-datetime`, `kaml`, and the Adventure bundle.
- **`paper`**: `common` (`paper-api` is `compileOnly`).
- **`velocity`**: `common` (`velocity-api` is `compileOnly`).
- **`link`**: JDK and Kotlin standard library only.
- **`database`**: `common`, Exposed (`exposed-core`, `exposed-jdbc`, `exposed-migration-jdbc`), HikariCP, and the SQLite, MariaDB, and MySQL JDBC drivers.
- **`redis`**: Jedis (`redis.clients:jedis`), `kaml`, and `kotlinx-serialization-json`.

## Gradle (Kotlin DSL)

### Standard Gradle projects

**File** `build.gradle.kts`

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
    // Pick one platform artifact:
    api("com.xalitoria.util:paper:0.12.0")             // Paper / Folia plugin
    // api("com.xalitoria.util:velocity:0.12.0")       // Velocity 4 proxy plugin
    // compileOnly("com.xalitoria.util:common:0.12.0") // Platform-neutral submodule

    // Optional siblings:
    api("com.xalitoria:database:0.2.5")
    api("com.xalitoria:link:0.1.2")
    api("com.xalitoria:redis:0.1.2")
}
```

### With the `xali-gradle` version catalog

Projects applying `mc.xalitoria:xali-catalog`, `mc.xalitoria.minecraft`, and `mc.xalitoria.conventions` use the catalog aliases directly:

**File** `paper/build.gradle.kts`

```kotlin
dependencies {
    api(libs.xalicraft.util.paper)
    api(libs.xalicraft.database)
    api(libs.xalicraft.link)
}
```

**File** `velocity/build.gradle.kts`

```kotlin
dependencies {
    api(libs.xalicraft.util.velocity)
    api(libs.xalicraft.link)
    api(libs.xalicraft.redis)
}
```

**File** `common/build.gradle.kts`

```kotlin
dependencies {
    compileOnly(libs.xalicraft.util.common)
    compileOnly(libs.xalicraft.link)
}
```

**File** `build.gradle.kts` *(standalone `color` consumer)*

```kotlin
dependencies {
    api(libs.xalicraft.color)
}
```

## Maven

**File** `pom.xml`

```xml
<repositories>
    <repository>
        <id>xalitoria-releases</id>
        <url>https://maven.xali.host/releases</url>
    </repository>
</repositories>

<dependencies>
    <!-- Paper / Folia plugin (re-exports common and color) -->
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

Paper and Velocity plugins built with `mc.xalitoria.minecraft` download `api(...)` dependencies into `libraries/` at startup instead of shading them into the plugin jar:

| Configuration | Behavior | Use for |
|---|---|---|
| `api(...)` | Written to the plugin's runtime library list and downloaded into `libraries/` on startup; omitted from the shaded jar. | Published Maven artifacts (`util:paper`, `util:velocity`, `database`, `redis`, `link`, `color`). |
| `implementation(...)` | Shaded into the plugin jar. | Local project modules (such as `:common`) or libraries that must be bundled. |
| `compileOnly(...)` | Compile classpath only; neither downloaded nor shaded. | Platform APIs (`paper-api`, `velocity-api`), optional hooks, and `util:common` inside a shared `:common` submodule. |

> [!TIP]
> Without `mc.xalitoria.minecraft`, either register `com.xalitoria.util:paper` and `https://maven.xali.host/releases` in your Paper `PluginLoader`, or switch `api(...)` to `implementation(...)` and shade it.

## Building locally

1. Clone the repository and run all unit tests:

```console
user $ git clone https://github.com/Xalitoria/xali-util.git
user $ cd xali-util
user $ ./gradlew test
```

2. Install unpublished jars into the local Maven repository (`~/.m2`) to test against another local project:

```console
user $ ./gradlew publishToMavenLocal
```

> [!NOTE]
> Downstream builds resolve published releases from `https://maven.xali.host/releases` and fall back to `mavenLocal()` when configured.

## Publishing order

Downstream POM files pin the exact versions they were built against. Publish in dependency order:

1. `color` (`com.xalitoria:color`) — no Xali dependencies.
2. `common` (`com.xalitoria.util:common`) — depends on `color`.
3. `paper`, `velocity`, `database` — depend on `common`.
4. `link` and `redis` — no Xali dependencies; publish in any order.

```console
user $ ./gradlew :color:publish :common:publish :paper:publish :velocity:publish :link:publish :database:publish :redis:publish
```

Credentials are read from `MAVEN_USER` and `MAVEN_TOKEN` (environment variables) or `maven.user` and `maven.token` (Gradle properties).

> [!WARNING]
> `https://maven.xali.host/releases` allows overwrites, and Minecraft servers cache downloaded jars under `libraries/`. Never overwrite a published version — bump the version in `build.gradle.kts`, publish the new release, and update your version catalog.

## See also

- [Messages and Colors](Messages-and-Colors) — messaging helpers, `SafeFiller`, and `com.xalitoria.util.color`.
- [Public API](Public-API) — copy-pasteable cookbook for all seven libraries.
