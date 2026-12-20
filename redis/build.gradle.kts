import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// What plugins need of Redis, the same for each of them: the `redis` section of the configuration, a connection that is kept up and
// retried, and a hash of values where the newest save wins. It takes nothing from `util`, so the proxy halves can use it without
// the rest. Jedis, kaml and the serialization library are `api` because the server downloads what a plugin lists when it loads, and
// nothing else brings them.

plugins {
    kotlin("plugin.serialization")
    `maven-publish`
}

group = "com.xalitoria.util"
version = "0.1.3"

dependencies {
    api(libs.jedis)
    api(libs.kaml)
    api(libs.kotlinx.serialization)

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
