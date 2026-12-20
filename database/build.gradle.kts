import mc.xalitoria.gradle.sibling
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// How a plugin opens its database: one HikariCP pool, the Exposed connection on it and the schema, the same way for every plugin.
// Drivers are `api` because the server downloads what a plugin lists when it loads, and nothing else brings them.

plugins {
    `maven-publish`
}

group = "com.xalitoria.util"
version = "0.2.6"

dependencies {
    api(sibling("common"))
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
