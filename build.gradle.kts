plugins {
    kotlin("jvm")
    id("mc.xalitoria.conventions")
}

// Aggregator for the util libraries: common, paper, velocity, color, link, database and redis.
// Each subproject declares its own group, version, toolchain and maven-publish publication.
