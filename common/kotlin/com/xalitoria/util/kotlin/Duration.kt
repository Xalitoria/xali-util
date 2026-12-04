package com.xalitoria.util.kotlin

import kotlin.time.Duration

/**
 * Reads a time written like `30s`, `5m`, `2h`, `1d` or `1h 30m`. Throws an [IllegalArgumentException] that names [key], the
 * setting it was written in, when [text] is not a time or is negative.
 */
fun parseDuration(key: String, text: String): Duration {
    val parsed = try {
        Duration.parse(text.trim())
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("$key: '$text' is not a time. Write it like 30s, 5m, 2h or 1h 30m", e)
    }
    require(parsed.isFinite()) { "$key: '$text' must be finite" }
    require(!parsed.isNegative()) { "$key: '$text' must not be negative" }
    return parsed
}
