import mc.xalitoria.gradle.sibling
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Platform-independent string constants, safe template filling, localized placeholders, pagination metadata,
// time-unit words, and MiniMessage/color escaping. Compile-time `const val` English strings keep player and
// validation wording uniform across every module without depending on Adventure, Paper, or Velocity.

plugins {
    kotlin("plugin.serialization")
    `maven-publish`
}

group = "com.xalitoria.util"
version = "0.1.0"

dependencies {
    api(sibling("color"))
    api(libs.kotlinx.serialization.core)

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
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
