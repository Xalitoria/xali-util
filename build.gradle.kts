plugins {
    kotlin("jvm")
    id("mc.xalitoria.conventions")
}

// Aggregator for the util libraries: color, strings, common, paper, velocity, link, database and redis.
// Each subproject declares its own group, version, toolchain and maven-publish publication.
