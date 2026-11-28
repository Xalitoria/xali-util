import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("mc.xalitoria.conventions")
    `maven-publish`
}

group = "com.xalitoria"
version = "0.2.0"

dependencies {
    api(libs.mixbox)
    api(libs.bundles.adventure)
    testImplementation(kotlin("test"))
}

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
    toolchain {
        languageVersion = JavaLanguageVersion.of(8)
    }
    disableAutoTargetJvm()
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_1_8)
    jvmToolchain(8)
}
