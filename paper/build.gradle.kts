import mc.xalitoria.gradle.repo.mavenPaperMC
import mc.xalitoria.gradle.sibling
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Paper and Folia helpers on top of `:util:common`: Folia-safe schedulers, Brigadier helpers, player/vanish visibility,
// built-in player/world/time placeholders, Location/Vector serializers and relational Bukkit `Recipient` extensions.

plugins {
    kotlin("plugin.serialization")
    `maven-publish`
}

group = "com.xalitoria.util"
version = "0.13.0"

repositories {
    mavenPaperMC()
}

dependencies {
    api(sibling("common"))

    compileOnly(libs.paper.api)

    testImplementation(kotlin("test"))
    testImplementation(libs.paper.api)
}

tasks.test {
    useJUnitPlatform()
    // The library targets Java 11, but the Paper API it is tested against requires Java 25.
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
