import mc.xalitoria.gradle.repo.mavenPaperMC
import mc.xalitoria.gradle.sibling
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Velocity proxy helpers on top of `:util:common`: Brigadier command and permission helpers, scheduler and coroutine
// scope helpers, SLF4J logger formatting, and Velocity `Player` extensions for `Recipient`.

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

    compileOnly(libs.velocity.api)

    testImplementation(kotlin("test"))
    testImplementation(libs.velocity.api)
}

tasks.test {
    useJUnitPlatform()
    // The library targets Java 17, but Adventure 5.x requires Java 21+ at test runtime.
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
    disableAutoTargetJvm()
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
    jvmToolchain(17)
}
