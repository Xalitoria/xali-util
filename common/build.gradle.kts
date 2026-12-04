import mc.xalitoria.gradle.sibling
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Platform-independent utilities shared by Paper, Velocity and `common` modules: YAML config files, database config,
// Adventure message helpers (`Audience`, `Logger`, `Pager`, `LocalizedPlaceholders`, `SafeFiller`), serializable
// message types (`State`, `Recipient`, `StringList`), durations, ticks, periods, offline caching and forwarding secret.

plugins {
    kotlin("plugin.serialization")
    `maven-publish`
}

group = "com.xalitoria.util"
version = "0.11.1"

dependencies {
    api(sibling("color"))
    api(libs.kotlinx.coroutines)
    api(libs.kotlinx.serialization.core)
    api(libs.kotlinx.serialization)
    api(libs.kotlinx.datetime)
    api(libs.kaml)
    api(libs.bundles.adventure)

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    // The library targets Java 11, but Adventure 5.x requires Java 21+ at test runtime.
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
    toolchain {
        languageVersion = JavaLanguageVersion.of(11)
    }
    disableAutoTargetJvm()
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_11)
    jvmToolchain(11)
}
