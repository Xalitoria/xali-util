package com.xalitoria.util.color

import com.scrtwpns.Mixbox
import kotlin.math.roundToInt
import java.awt.Color as JColor

/** 24-bit RGB color with interpolation, Mixbox pigment blending, and Minecraft/ANSI formatting helpers. */
@Suppress("unused")
class Color(red: Int, green: Int, blue: Int, strict: Boolean = false): AnsiColor {
    val red: Int = if (strict) { require(red in range) { "Red component must be between 0 and 255" }; red } else red.coerceIn(range)
    val green: Int = if (strict) { require(green in range) { "Green component must be between 0 and 255" }; green } else green.coerceIn(range)
    val blue: Int = if (strict) { require(blue in range) { "Blue component must be between 0 and 255" }; blue } else blue.coerceIn(range)
    override val hexFg: Int = (this.red shl 16) + (this.green shl 8) + this.blue

    constructor(rgb: Int, strict: Boolean = false) : this(
        rgb shr 16 and 0xFF,
        rgb shr 8 and 0xFF,
        rgb and 0xFF,
        strict
    )

    /** RGB channel triple for destructuring a [Color]. */
    data class Destructured(val red: Int, val green: Int, val blue: Int)

    val destructured: Destructured get() = Destructured(red, green, blue)

    override fun toString(): String {
        val hex = hexFg
        val chars = CharArray(6)
        chars[0] = HEX_UPPER[(hex ushr 20) and 0xF]
        chars[1] = HEX_UPPER[(hex ushr 16) and 0xF]
        chars[2] = HEX_UPPER[(hex ushr 12) and 0xF]
        chars[3] = HEX_UPPER[(hex ushr 8) and 0xF]
        chars[4] = HEX_UPPER[(hex ushr 4) and 0xF]
        chars[5] = HEX_UPPER[hex and 0xF]
        return String(chars)
    }

    override fun equals(other: Any?): Boolean = this === other || (other is Color && hexFg == other.hexFg)

    override fun hashCode(): Int = hexFg

    val ampString: String get() = "&#" + toString()
    val javaColor: JColor get() = JColor(red, green, blue)

    override val ansiFg: String get() = "${ANSI_ESC}38;2;$red;$green;$blue" + "m"
    override val ansiBg: String get() = "${ANSI_ESC}48;2;$red;$green;$blue" + "m"

    /** Returns the squared Euclidean RGB distance between this color and [color]. */
    fun distance(color: Color): Int =
        (color.red - red).let { it * it } +
        (color.green - green).let { it * it } +
        (color.blue - blue).let { it * it }

    /** Linearly interpolates in RGB space toward [mixTo] by [factor] clamped to `[0, 1]`. */
    fun interpolate(mixTo: Color, factor: Float): Color = (if (factor.isNaN()) 0F else factor.coerceIn(0F, 1F)).let {
        Color(
            (red * (1 - it) + mixTo.red * it).roundToInt(),
            (green * (1 - it) + mixTo.green * it).roundToInt(),
            (blue * (1 - it) + mixTo.blue * it).roundToInt()
        )
    }

    /** Perceptually blends toward [mixTo] using Mixbox pigment mixing by [factor] clamped to `[0, 1]`. */
    fun mixbox(mixTo: Color, factor: Float): Color =
        Mixbox.lerp(hexFg, mixTo.hexFg, if (factor.isNaN()) 0F else factor.coerceIn(0F, 1F)).let(::Color)

    /** Produces `[steps] + 1` linearly interpolated colors from this color to [color] (or `[this]` if [steps] `<= 0`). */
    fun interpolateToList(color: Color, steps: Int): List<Color> =
        if (steps <= 0) [this] else (0..steps).map { interpolate(color, it.toFloat() / steps) }

    /** Formats this color as a Mojang section-sign hex sequence (`§x§r§r§g§g§b§b`). */
    fun hexMojang(): String = formatPrefixedHex(SECTION)

    /** Formats this color as a Bukkit ampersand hex sequence (`&x&r&r&g&g&b&b`). */
    fun hexBukkit(): String = formatPrefixedHex(COLOR_DELIM)

    private fun formatPrefixedHex(delim: Char): String {
        val hex = hexFg
        val chars = CharArray(14)
        chars[0] = delim
        chars[1] = 'x'
        chars[2] = delim; chars[3] = HEX_LOWER[(hex ushr 20) and 0xF]
        chars[4] = delim; chars[5] = HEX_LOWER[(hex ushr 16) and 0xF]
        chars[6] = delim; chars[7] = HEX_LOWER[(hex ushr 12) and 0xF]
        chars[8] = delim; chars[9] = HEX_LOWER[(hex ushr 8) and 0xF]
        chars[10] = delim; chars[11] = HEX_LOWER[(hex ushr 4) and 0xF]
        chars[12] = delim; chars[13] = HEX_LOWER[hex and 0xF]
        return String(chars)
    }

    /** Formats as a short legacy `§<code>` when matching a [CodedColor] exactly, otherwise [hexMojang]. */
    fun hexMinify(): String = CodedColor.nearest(this).let {
        if (it.hexFg == hexFg) "$SECTION${it.code}" else hexMojang()
    }

    companion object {
        val JColor.xColor get() = Color(red, green, blue)
        const val ANSI_ESC = "\u001B["
        val ANSI_LINK = CodedColor.AQUA.ansiFg
        private val range = 0..255
        private val HEX_UPPER = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'A', 'B', 'C', 'D', 'E', 'F')
        private val HEX_LOWER = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f')

        private fun hexDigit(c: Char): Int = when (c) {
            in '0'..'9' -> c - '0'
            in 'a'..'f' -> c - 'a' + 10
            in 'A'..'F' -> c - 'A' + 10
            else -> -1
        }

        private fun parseHex(query: String): Int {
            val start = if (query.isNotEmpty() && query[0] == '#') 1 else 0
            val len = query.length - start
            if (len == 6) {
                var value = 0
                for (i in start until query.length) {
                    val d = hexDigit(query[i])
                    if (d < 0) return -1
                    value = (value shl 4) or d
                }
                return value
            }
            if (len == 3) {
                val r = hexDigit(query[start]); if (r < 0) return -1
                val g = hexDigit(query[start + 1]); if (g < 0) return -1
                val b = hexDigit(query[start + 2]); if (b < 0) return -1
                return (r shl 20) or (r shl 16) or (g shl 12) or (g shl 8) or (b shl 4) or b
            }
            return -1
        }

        /** Parses a 3- or 6-digit hex code (with optional `#`) or [NamedColor] name, returning null if invalid. */
        operator fun get(query: String): Color? {
            val rgb = parseHex(query)
            if (rgb >= 0) return Color(rgb, true)
            return NamedColor[query]?.color
        }

        /** Parses the first Mojang section-sign color or `§x` hex sequence in [query], or null if none is found. */
        fun mojang(query: String): Color? {
            if (SECTION !in query) return null
            val result = mojangColorRegex.find(query)?.value ?: return null
            return when (result.length) {
                2 -> CodedColor[result[1]]?.color
                14 -> {
                    val r1 = hexDigit(result[3]); val r2 = hexDigit(result[5])
                    val g1 = hexDigit(result[7]); val g2 = hexDigit(result[9])
                    val b1 = hexDigit(result[11]); val b2 = hexDigit(result[13])
                    Color((r1 shl 20) or (r2 shl 16) or (g1 shl 12) or (g2 shl 8) or (b1 shl 4) or b2)
                }
                else -> null
            }
        }
    }
}
