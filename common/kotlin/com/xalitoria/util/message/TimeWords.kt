package com.xalitoria.util.message

import kotlinx.serialization.Serializable
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private val asciiDigitLocales = ConcurrentHashMap<Locale, Boolean>()

private data class IntegerFormatKey(val locale: Locale, val grouping: Boolean)

private val integerFormats = ThreadLocal.withInitial { HashMap<IntegerFormatKey, NumberFormat>(8) }

private fun usesAsciiDigits(locale: Locale): Boolean =
    asciiDigitLocales.computeIfAbsent(locale) { DecimalFormatSymbols.getInstance(it).zeroDigit == '0' }

private fun cachedIntegerFormat(locale: Locale, grouping: Boolean): NumberFormat {
    val map = integerFormats.get()
    val key = IntegerFormatKey(locale, grouping)
    map[key]?.let { return it }
    val created = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = grouping }
    if (map.size >= 64) map.clear()
    map[key] = created
    return created
}

/**
 * The words a language has for a length of time: "1 hour 5 minutes". A plugin puts one of these in its language file (the
 * keys are the property names), so a translation changes the units, the separator and what nothing is called.
 */
@Serializable
data class TimeWords(
    val day: String = "day",
    val days: String = "days",
    val hour: String = "hour",
    val hours: String = "hours",
    val minute: String = "minute",
    val minutes: String = "minutes",
    val second: String = "second",
    val seconds: String = "seconds",
    /** Between the parts: "1 hour[ ]5 minutes". */
    val separator: String = " ",
) {
    /**
     * [totalSeconds] as words, such as "1 hour 5 minutes", from days down to seconds; "0 seconds" for nothing or less. The
     * counts are written with [locale]'s digits and no grouping, unless [grouping] is on ("1,234 days").
     */
    fun duration(totalSeconds: Long, locale: Locale? = null, grouping: Boolean = false): String {
        val format = if (locale == null || (!grouping && usesAsciiDigits(locale))) null else cachedIntegerFormat(locale, grouping)
        val clamped = totalSeconds.coerceAtLeast(0L)
        if (clamped == 0L) {
            return if (format != null) "${format.format(0L)} $seconds" else "0 $seconds"
        }
        val d = clamped / 86_400L
        var rem = clamped % 86_400L
        val h = rem / 3_600L
        rem %= 3_600L
        val m = rem / 60L
        val s = rem % 60L

        val out = StringBuilder(32)
        fun appendPart(n: Long, one: String, many: String) {
            if (out.isNotEmpty()) out.append(separator)
            if (format != null) out.append(format.format(n)) else out.append(n)
            out.append(' ').append(if (n == 1L) one else many)
        }
        if (d > 0L) appendPart(d, day, days)
        if (h > 0L) appendPart(h, hour, hours)
        if (m > 0L) appendPart(m, minute, minutes)
        if (s > 0L) appendPart(s, second, seconds)
        return out.toString()
    }
}

/** The [Locale] a language file name such as `en-us` or `pt_BR` stands for; the root locale when it is blank. */
fun localeOf(language: String): Locale = Locale.forLanguageTag(language.trim().replace('_', '-'))
