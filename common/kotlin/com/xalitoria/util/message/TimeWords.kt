package com.xalitoria.util.message

import kotlinx.serialization.Serializable
import java.text.NumberFormat
import java.util.Locale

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
        val format = locale?.let { NumberFormat.getIntegerInstance(it).also { f -> f.isGroupingUsed = grouping } }
        fun count(n: Long) = format?.format(n) ?: n.toString()
        var left = totalSeconds.coerceAtLeast(0)
        val parts = ArrayList<String>(4)
        for ([size, one, many] in units) {
            val n = left / size
            left %= size
            if (n > 0) parts += "${count(n)} ${if (n == 1L) one else many}"
        }
        return parts.joinToString(separator).ifEmpty { "${count(0)} $seconds" }
    }

    private val units: List<Triple<Long, String, String>>
        get() = [Triple(86_400L, day, days), Triple(3_600L, hour, hours), Triple(60L, minute, minutes), Triple(1L, second, seconds)]
}

/** The [Locale] a language file name such as `en-us` or `pt_BR` stands for; the root locale when it is blank. */
fun localeOf(language: String): Locale = Locale.forLanguageTag(language.trim().replace('_', '-'))
