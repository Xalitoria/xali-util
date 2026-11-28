import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// How a plugin opens its database: one HikariCP pool, the Exposed connection on it and the schema, the same way for every plugin.
// Drivers are `api` because the server downloads what a plugin lists when it loads, and nothing else brings them.

plugins {
    `maven-publish`
}

group = "com.xalitoria"
version = "0.1.0"

dependencies {
    // Named for the parent, which is `:util` in the workspace and the root of this repository on its own.
    api(dependencies.project(parent!!.path))
    api(libs.exposed.core)
    api(libs.exposed.jdbc)
    api(libs.exposed.migration.jdbc)
    api(libs.bundles.database)

    testImplementation(kotlin("test"))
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

tasks.test {
    useJUnitPlatform()
}
