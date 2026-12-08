import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Color codes, hex colors, CMI gradients and named colors, for the Xali plugins and anything that reads them. It targets Java 8 and has
// no Minecraft API, so it is the library with the fewest reasons to change.

plugins {
    `maven-publish`
}

group = "com.xalitoria"
version = "0.3.3"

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

tasks.test {
    useJUnitPlatform()
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
}
