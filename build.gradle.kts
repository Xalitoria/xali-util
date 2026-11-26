import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("mc.xalitoria.conventions")
    kotlin("plugin.serialization")
    `maven-publish`
}

group = "com.xalitoria"
version = "0.7.0"

dependencies {
    api(libs.kotlinx.coroutines)
    api(libs.kotlinx.serialization.core)
    api(libs.kotlinx.serialization)
    api(libs.kotlinx.datetime)
    api(libs.xalicraft.color)
    api(libs.kaml)
    api(libs.bundles.adventure)

    compileOnly(libs.paper.api)

    testImplementation(kotlin("test"))
    testImplementation(libs.paper.api)
}

tasks.test {
    useJUnitPlatform()
    // The library targets Java 11, but the Paper API it is tested against does not run on it.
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
