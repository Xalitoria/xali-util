# Installation

All eight **XaliUtil** libraries are hosted on `https://maven.xali.host/releases`. Pick one platform library (`paper`, `velocity`, or `common`). Then add optional modules (`database`, `link`, `redis`, `strings`, or `color`) only when your plugin needs them.

## Artifact Coordinates

| Module | Group | Artifact | Version | Catalog Alias | Pulled-In Xali Libraries |
|---|---|---|---|---|---|
| `color` | `com.xalitoria.util` | `color` | `0.4.0` | `libs.xali.util.color` | *(none)* |
| `strings` | `com.xalitoria.util` | `strings` | `0.2.0` | `libs.xali.util.strings` | `com.xalitoria.util:color` |
| `common` | `com.xalitoria.util` | `common` | `0.14.0` | `libs.xali.util.common` | `com.xalitoria.util:strings`, `com.xalitoria.util:color` |
| `paper` | `com.xalitoria.util` | `paper` | `0.14.0` | `libs.xali.util.paper` | `com.xalitoria.util:common`, `com.xalitoria.util:strings`, `com.xalitoria.util:color` |
| `velocity` | `com.xalitoria.util` | `velocity` | `0.14.0` | `libs.xali.util.velocity` | `com.xalitoria.util:common`, `com.xalitoria.util:strings`, `com.xalitoria.util:color` |
| `link` | `com.xalitoria.util` | `link` | `0.2.0` | `libs.xali.util.link` | *(none)* |
| `database` | `com.xalitoria.util` | `database` | `0.3.0` | `libs.xali.util.database` | `com.xalitoria.util:common`, `com.xalitoria.util:strings`, `com.xalitoria.util:color` |
| `redis` | `com.xalitoria.util` | `redis` | `0.1.3` | `libs.xali.util.redis` | *(none)* |

### Transitive Runtime Libraries

"Transitive" dependencies are helper libraries that Gradle or Maven downloads automatically when you add one XaliUtil artifact. Each XaliUtil module declares its runtime helpers with `api(...)`. That way Paper and Velocity can download them automatically when your server starts:

- **`color`**: Mixbox (`com.scrtwpns:mixbox`) only — Java 8, Adventure-free.
- **`strings`**: `color` and `kotlinx-serialization-core` — Java 11, Adventure-free.
- **`common`**: `strings`, `kotlinx-coroutines-core`, `kotlinx-serialization-core`, `kotlinx-serialization-json`, `kaml`, and the Adventure bundle.
- **`paper`**: `common` (`paper-api` is `compileOnly`).
- **`velocity`**: `common` (`velocity-api` is `compileOnly`).
- **`link`**: JDK and Kotlin standard library only.
- **`database`**: `common`, Exposed (`exposed-core`, `exposed-jdbc`, `exposed-migration-jdbc`), HikariCP, and the SQLite, MariaDB, MySQL, and PostgreSQL JDBC drivers.
- **`redis`**: Jedis (`redis.clients:jedis`), `kaml`, and `kotlinx-serialization-json`.

## Adding XaliUtil to Your Project

### Gradle (Kotlin DSL)

#### Standard Gradle Projects

To use `api(...)`, apply the `kotlin("jvm")` or `java-library` Gradle plugin in your project.

Keep in mind that `api(...)` only triggers automatic startup downloads when you use the `mc.xalitoria.minecraft` plugin. If you do not use `mc.xalitoria.minecraft`, switch to `implementation(...)` and shade the library into your jar, or add a custom Paper `PluginLoader` (see [Runtime Loading](Installation#runtime-loading-api-vs-shading)).

**File:** `build.gradle.kts`
```kotlin
repositories {
    maven("https://maven.xali.host/releases") {
        content {
            includeGroup("com.xalitoria.util")
        }
    }
    mavenCentral()
}

dependencies {
    // Pick one platform library:
    api("com.xalitoria.util:paper:0.14.0")             // Paper / Folia plugin
    // api("com.xalitoria.util:velocity:0.14.0")       // Velocity 4 proxy plugin
    // compileOnly("com.xalitoria.util:common:0.14.0") // Shared submodule (no platform API)

    // Optional extra libraries:
    api("com.xalitoria.util:database:0.3.0")
    api("com.xalitoria.util:link:0.2.0")
    api("com.xalitoria.util:redis:0.1.3")
}
```

#### With the xali-gradle Version Catalog

Projects using `mc.xalitoria:xali-catalog`, `mc.xalitoria.minecraft`, and `mc.xalitoria.conventions` can use `libs.*` aliases instead of writing version numbers by hand:

**File:** `paper/build.gradle.kts`
```kotlin
dependencies {
    api(libs.xali.util.paper)
    api(libs.xali.util.database)
    api(libs.xali.util.link)
}
```

**File:** `velocity/build.gradle.kts`
```kotlin
dependencies {
    api(libs.xali.util.velocity)
    api(libs.xali.util.link)
    api(libs.xali.util.redis)
}
```

**File:** `common/build.gradle.kts`
```kotlin
dependencies {
    compileOnly(libs.xali.util.common)
    compileOnly(libs.xali.util.link)
}
```

**File:** `build.gradle.kts` (standalone `color` consumer)
```kotlin
dependencies {
    api(libs.xali.util.color)
}
```

### Maven

**File:** `pom.xml`
```xml
<repositories>
    <repository>
        <id>xalitoria-releases</id>
        <url>https://maven.xali.host/releases</url>
    </repository>
</repositories>

<dependencies>
    <!-- Paper / Folia plugin (re-exports common, strings, and color) -->
    <dependency>
        <groupId>com.xalitoria.util</groupId>
        <artifactId>paper</artifactId>
        <version>0.14.0</version>
    </dependency>

    <!-- Optional extra libraries -->
    <dependency>
        <groupId>com.xalitoria.util</groupId>
        <artifactId>database</artifactId>
        <version>0.3.0</version>
    </dependency>
    <dependency>
        <groupId>com.xalitoria.util</groupId>
        <artifactId>link</artifactId>
        <version>0.2.0</version>
    </dependency>
    <dependency>
        <groupId>com.xalitoria.util</groupId>
        <artifactId>redis</artifactId>
        <version>0.1.3</version>
    </dependency>
</dependencies>
```

## Runtime Loading (`api` vs. Shading)

"Shading" means copying a library's files directly inside your plugin jar. That makes plugin jars much larger and slower to upload.

When you build with `mc.xalitoria.minecraft`, `api(...)` libraries stay out of your jar. Instead, Paper or Velocity downloads them into its `libraries/` folder automatically on startup:

| Configuration | What Happens | Use For |
|---|---|---|
| `api(...)` | Listed in your plugin's runtime library list and downloaded into `libraries/` on startup. Not copied into the shaded jar. | Published Maven libraries (`util:paper`, `util:velocity`, `util:common`, `util:strings`, `util:database`, `util:redis`, `util:link`, `util:color`). |
| `implementation(...)` | Shaded (bundled) inside your plugin jar. | Local project modules (like `:common`) or libraries you want inside your jar. |
| `compileOnly(...)` | Used only while compiling. Never downloaded or shaded. | Server APIs (`paper-api`, `velocity-api`), optional plugin hooks, and `util:common` inside a shared `:common` submodule. |

> [!TIP]
> Not using `mc.xalitoria.minecraft`? Either register `com.xalitoria.util:paper` and `https://maven.xali.host/releases` in your own Paper `PluginLoader`, or use `implementation(...)` and shade it with Shadow.

## Building Locally

1. Clone the repo and run all unit tests:

   ```bash
   git clone https://github.com/Xalitoria/xali-util.git
   cd xali-util
   ./gradlew test
   ```

2. Install unpublished jars into your local Maven cache (`~/.m2`) so another local project can use them:

   ```bash
   ./gradlew publishToMavenLocal
   ```

> [!NOTE]
> Downstream builds fetch published releases from `https://maven.xali.host/releases`. To test your local `~/.m2` build in another Gradle project, add a scoped `mavenLocal()` block above it in `repositories { ... }`:
>
> ```kotlin
> repositories {
>     mavenLocal {
>         content {
>             includeGroup("com.xalitoria.util")
>         }
>     }
>     maven("https://maven.xali.host/releases")
> }
> ```

## Publishing Order

Each published library's POM file pins the exact versions it was built with. Always publish from the bottom up so every library finds the versions it depends on:

1. `color` (`com.xalitoria.util:color`) — no Xali dependencies.
2. `strings` (`com.xalitoria.util:strings`) — depends on `color`.
3. `common` (`com.xalitoria.util:common`) — depends on `strings`.
4. `paper`, `velocity`, `database` — depend on `common`.
5. `link` and `redis` — no Xali dependencies; publish in any order.

```bash
./gradlew :color:publish :strings:publish :common:publish :paper:publish :velocity:publish :link:publish :database:publish :redis:publish
```

Publishing reads credentials from `MAVEN_USER` and `MAVEN_TOKEN` (environment variables) or `maven.user` and `maven.token` (Gradle properties).

> [!WARNING]
> `https://maven.xali.host/releases` allows overwrites, and Minecraft servers cache downloaded jars in `libraries/`. Never overwrite an already-published version. Bump the version in `build.gradle.kts`, publish the new release, and update your version catalog.

## See Also

- [Messages and Colors](Messages-and-Colors) — messaging helpers, `util:strings`, `SafeFiller`, and `com.xalitoria.util.color`.
- [Public API](Public-API) — copy-and-paste Kotlin recipes for all eight libraries (plus Java examples for key shared APIs).
