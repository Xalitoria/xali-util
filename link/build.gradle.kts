import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The signed message a plugin's halves send each other over a plugin channel. It uses nothing but the JDK, so the proxy half, the
// `common` module and the server half can all take it without taking the rest of util.

plugins {
    `maven-publish`
}

group = "com.xalitoria.util"
version = "0.2.0"

dependencies {
    testImplementation(kotlin("test"))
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

tasks.test {
    useJUnitPlatform()
}
