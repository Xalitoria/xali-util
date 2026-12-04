package com.xalitoria.util.bukkit.placeholder

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The values of the player placeholders that need no server: how a yaw is written as a direction, how a world's time is written as a
 * clock, how a ping is colored, and how the `{prefix_name}` keys of a text are found. They follow what PlaceholderAPI's Player
 * expansion writes, so a text moves between the two.
 */
internal object PlayerValues {
    /** What a yaw of 0, 45, 90... faces: Minecraft's yaw 0 is south and 90 is west. */
    private val FACING = arrayOf("S", "SW", "W", "NW", "N", "NE", "E", "SE")

    /** The way [yaw] faces, as `N`, `NE`, `E`, `SE`, `S`, `SW`, `W` or `NW`. */
    fun direction(yaw: Float): String = FACING[Math.round(yaw / 45f) and 7]

    /** The axis [yaw] faces along: `+Z` is south, `-X` is west, `-Z` is north and `+X` is east. */
    fun directionXz(yaw: Float): String {
        val turn = ((yaw % 360f) + 360f) % 360f
        return when {
            turn < 45f || turn >= 315f -> "+Z"
            turn < 135f -> "-X"
            turn < 225f -> "-Z"
            else -> "+X"
        }
    }

    /** A world's [time] (ticks of the day, 0 is 06:00) as `HH:mm`. */
    fun clock24(time: Long): String {
        val day = Math.floorMod(time, 24_000L)
        return String.format(Locale.ROOT, "%02d:%02d", (day / 1000 + 6) % 24, day % 1000 * 60 / 1000)
    }

    /** A world's [time] as `h:mm AM` or `h:mm PM`. */
    fun clock12(time: Long): String {
        val day = Math.floorMod(time, 24_000L)
        val hour = (day / 1000 + 6) % 24
        val shown = if (hour % 12 == 0L) 12 else hour % 12
        return String.format(Locale.ROOT, "%d:%02d %s", shown, day % 1000 * 60 / 1000, if (hour < 12) "AM" else "PM")
    }

    /** [ping] with the color of how good it is, the way a tab list shows it: green up to 50 ms, yellow up to 100, red above. */
    fun coloredPing(ping: Int): String = (if (ping > 100) "§c" else if (ping > 50) "§e" else "§a") + ping

    /** `DARK_FOREST` as `Dark Forest`. */
    fun capitalized(name: String): String =
        name.split('_').filter { it.isNotEmpty() }.joinToString(" ") { word -> word.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) } }

    private val DATE = DateTimeFormatter.ofPattern("MM/dd/yy HH:mm:ss", Locale.US)

    /** [millis] (since the epoch) as `MM/dd/yy HH:mm:ss` in the server's time zone; empty for 0, which is what a player who never played has. */
    fun date(millis: Long): String =
        if (millis <= 0) "" else DATE.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(millis))

    private val patternCache = ConcurrentHashMap<String, Regex>()
    private val ignoreCasePatternCache = ConcurrentHashMap<String, Regex>()

    /**
     * Fills every `{<prefix><key>}` of [message] with what [value] answers for it, given the key as written and in lower case. A key that
     * [value] does not know, and a key that it fails on, is left as written, so what is not ours stays for the next filler.
     * [value] is not asked for what the text does not use.
     */
    fun fill(message: String, prefix: String, value: (key: String, raw: String) -> String?): String {
        if (!message.contains("{$prefix")) return message
        val regex = patternCache.computeIfAbsent(prefix) { Regex("\\{${Regex.escape(it)}([^{}]+)\\}") }
        return regex.replace(message) { match ->
            val raw = match.groupValues[1]
            try {
                value(raw.lowercase(Locale.ROOT), raw)
            } catch (e: RuntimeException) {
                null
            } ?: match.value
        }
    }

    fun fillIgnoreCase(message: String, prefix: String, value: (key: String, raw: String) -> String?): String {
        if (!message.contains("{$prefix", ignoreCase = true)) return message
        val regex = ignoreCasePatternCache.computeIfAbsent(prefix) {
            Regex("\\{${Regex.escape(it)}([^{}]+)\\}", RegexOption.IGNORE_CASE)
        }
        return regex.replace(message) { match ->
            val raw = match.groupValues[1]
            try {
                value(raw.lowercase(Locale.ROOT), raw)
            } catch (e: RuntimeException) {
                null
            } ?: match.value
        }
    }
}
