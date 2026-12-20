package com.xalitoria.util.paper.placeholder

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
        name.split('_').filter { it.isNotEmpty() }.joinToString(" ") { word -> word.lowercase(ROOT).replaceFirstChar { it.uppercase(
            ROOT
        ) } }

    private val DATE = DateTimeFormatter.ofPattern("MM/dd/yy HH:mm:ss", US)
    @Volatile private var cachedDateZone: ZoneId = ZoneId.systemDefault()
    @Volatile private var cachedDateFormatter: DateTimeFormatter = DATE.withZone(cachedDateZone)

    /** [millis] (since the epoch) as `MM/dd/yy HH:mm:ss` in the server's time zone; empty for 0, which is what a player who never played has. */
    fun date(millis: Long): String {
        if (millis <= 0) return ""
        val zone = ZoneId.systemDefault()
        val fmt = if (zone == cachedDateZone) cachedDateFormatter else DATE.withZone(zone).also {
            cachedDateZone = zone
            cachedDateFormatter = it
        }
        return fmt.format(Instant.ofEpochMilli(millis))
    }

    /**
     * Fills every `{<prefix><key>}` of [message] with what [value] answers for it, given the key as written and in lower case. A key that
     * [value] does not know, and a key that it fails on, is left as written, so what is not ours stays for the next filler.
     * [value] is not asked for what the text does not use.
     */
    fun fill(message: String, prefix: String, value: (key: String, raw: String) -> String?): String =
        fillInternal(message, prefix, ignoreCase = false, value = value)

    /** Case-insensitive variant of [fill] for matching `{<prefix><key>}` placeholders. */
    fun fillIgnoreCase(message: String, prefix: String, value: (key: String, raw: String) -> String?): String =
        fillInternal(message, prefix, ignoreCase = true, value = value)

    /**
     * Single-pass resolution for two disjoint prefixes ([prefixA] and [prefixB]), guaranteeing substituted values
     * from one prefix are never re-scanned by the second prefix.
     */
    fun fillPair(
        message: String,
        prefixA: String,
        prefixB: String,
        value: (prefix: String, key: String, raw: String) -> String?,
    ): String {
        val len = message.length
        var open = message.indexOf('{')
        if (open < 0) return message
        var out: StringBuilder? = null
        var lastCopied = 0
        while (open >= 0 && open + 1 < len) {
            val matchedPrefix = when {
                open + 1 + prefixA.length < len && message.regionMatches(open + 1, prefixA, 0, prefixA.length) -> prefixA
                open + 1 + prefixB.length < len && message.regionMatches(open + 1, prefixB, 0, prefixB.length) -> prefixB
                else -> null
            }
            if (matchedPrefix != null) {
                val keyStart = open + 1 + matchedPrefix.length
                var close = -1
                var nestedOpen = -1
                var j = keyStart
                while (j < len) {
                    val c = message[j]
                    if (c == '}') {
                        close = j
                        break
                    }
                    if (c == '{') {
                        nestedOpen = j
                        break
                    }
                    j++
                }
                if (close > keyStart) {
                    val raw = message.substring(keyStart, close)
                    val replaced = try {
                        value(matchedPrefix, raw.lowercase(ROOT), raw)
                    } catch (_: RuntimeException) {
                        null
                    }
                    if (replaced != null) {
                        val sb = out ?: StringBuilder(len + 16).also { out = it }
                        sb.append(message, lastCopied, open).append(replaced)
                        lastCopied = close + 1
                    }
                    open = message.indexOf('{', close + 1)
                    continue
                }
                if (nestedOpen >= 0) {
                    open = nestedOpen
                    continue
                }
                if (close == keyStart) {
                    open = message.indexOf('{', close + 1)
                    continue
                }
                break
            }
            open = message.indexOf('{', open + 1)
        }
        val sb = out ?: return message
        if (lastCopied < len) sb.append(message, lastCopied, len)
        return sb.toString()
    }

    private inline fun fillInternal(
        message: String,
        prefix: String,
        ignoreCase: Boolean,
        value: (key: String, raw: String) -> String?,
    ): String {
        val len = message.length
        val prefixLen = prefix.length
        var open = message.indexOf('{')
        if (open < 0) return message
        var out: StringBuilder? = null
        var lastCopied = 0
        while (open >= 0 && open + 1 + prefixLen < len) {
            val keyStart = open + 1 + prefixLen
            if (message.regionMatches(open + 1, prefix, 0, prefixLen, ignoreCase = ignoreCase)) {
                var close = -1
                var nestedOpen = -1
                var j = keyStart
                while (j < len) {
                    val c = message[j]
                    if (c == '}') {
                        close = j
                        break
                    }
                    if (c == '{') {
                        nestedOpen = j
                        break
                    }
                    j++
                }
                if (close > keyStart) {
                    val raw = message.substring(keyStart, close)
                    val replaced = try {
                        value(raw.lowercase(ROOT), raw)
                    } catch (_: RuntimeException) {
                        null
                    }
                    if (replaced != null) {
                        val sb = out ?: StringBuilder(len + 16).also { out = it }
                        sb.append(message, lastCopied, open).append(replaced)
                        lastCopied = close + 1
                    }
                    open = message.indexOf('{', close + 1)
                    continue
                }
                if (nestedOpen >= 0) {
                    open = nestedOpen
                    continue
                }
                if (close == keyStart) {
                    open = message.indexOf('{', close + 1)
                    continue
                }
                break
            }
            open = message.indexOf('{', open + 1)
        }
        val sb = out ?: return message
        if (lastCopied < len) sb.append(message, lastCopied, len)
        return sb.toString()
    }
}
