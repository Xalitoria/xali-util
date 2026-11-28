import org.gradle.api.tasks.bundling.Jar
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("mc.xalitoria.conventions")
    kotlin("plugin.serialization")
    `maven-publish`
}

group = "com.xalitoria"
version = "0.8.0"

dependencies {
    api(libs.kotlinx.coroutines)
    api(libs.kotlinx.serialization.core)
    api(libs.kotlinx.serialization)
    api(libs.kotlinx.datetime)
    // The colors are a library of this repository: the project in the workspace, and the repository's own `color` on its own.
    api(dependencies.project("${project.path}:color".replace("::", ":")))
    api(libs.kaml)
    api(libs.bundles.adventure)

    compileOnly(libs.paper.api)

    testImplementation(kotlin("test"))
    testImplementation(libs.paper.api)
}

// util holds the other libraries of this repository (`link`, `database`) and has sources of its own. The conventions of xali-gradle leave
// a project that holds others without jars, as an aggregator has none, so they are switched on again here, after the conventions' own setup.
afterEvaluate {
    tasks.withType<Jar>().configureEach { enabled = true }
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
