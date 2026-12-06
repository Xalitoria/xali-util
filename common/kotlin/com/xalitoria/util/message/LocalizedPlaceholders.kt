package com.xalitoria.util.message

import java.text.NumberFormat
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Named, localized values for a message: `{player}`, `{amount|number}`, `{time|duration}`, `{count|plural:hour,hours}`. A message
 * is a template in the language file, and what fills it is up to the language: the [locale] writes numbers and dates, [words]
 * the lengths of time, and the template itself says where a plural or a format goes, so a translation can reorder all of it.
 *
 * A value is set with [with] (this object is not changed; a new one is returned). A name that has no value is left as written,
 * so `{0}` and the positional [formatArgs] still work in the same message. It is a [Placeholderable] too, so it can stand where
 * one is asked for, and a [prefix] puts its names under one (`{player_name}`).
 *
 * | Format | Value | Writes |
 * |---|---|---|
 * | *(none)* | anything | `toString()` |
 * | `number`, `number:2` | a number | grouped by the locale, with at most that many decimals (default 0 for whole numbers, 2 otherwise) |
 * | `duration` | seconds | [TimeWords.duration] |
 * | `duration:ms` | milliseconds | the same |
 * | `plural:one,other` | a number | the first for 1, the second for all else |
 * | `date:yyyy-MM-dd` | milliseconds since the epoch, or an [Instant] | in UTC, in the locale's names; the default pattern is `yyyy-MM-dd` |
 * | `upper`, `lower` | anything | in the locale's case |
 */
class LocalizedPlaceholders private constructor(
    val locale: Locale,
    val words: TimeWords,
    private val values: Map<String, Any?>,
) : Placeholderable {
    constructor(locale: Locale = Locale.ROOT, words: TimeWords = TimeWords()) : this(locale, words, emptyMap())

    /** A copy that also has [name] set to [value]. */
    fun with(name: String, value: Any?): LocalizedPlaceholders = LocalizedPlaceholders(locale, words, values + (name to value))

    /** A copy with every `name to value` of [pairs] set. */
    fun with(vararg pairs: Pair<String, Any?>): LocalizedPlaceholders = LocalizedPlaceholders(locale, words, values + pairs)

    /** [template] with every placeholder it has a value for filled in. */
    fun fill(template: String, prefix: String = ""): String {
        if (values.isEmpty() || '{' !in template) return template
        return fillResolved(template, prefix) { key ->
            if (key in values) values[key] else MISSING
        }
    }

    internal inline fun fillResolved(template: String, prefix: String = "", crossinline resolve: (String) -> Any?): String {
        if ('{' !in template) return template
        return PATTERN.replace(template) { match ->
            val name = match.groupValues[1]
            if (prefix.isNotEmpty() && !name.startsWith(prefix)) return@replace match.value
            val key = if (prefix.isEmpty()) name else name.substring(prefix.length)
            val resolved = resolve(key)
            if (resolved === MISSING) return@replace match.value
            format(resolved, match.groupValues[2], match.groups[3]?.value) ?: match.value
        }
    }

    override fun setPlaceholders(message: String, prefix: String): String = fill(message, prefix)

    private fun format(value: Any?, format: String, argument: String?): String? = when (format) {
        "" -> value.toString()
        "number" -> number(value, argument)
        "duration" -> words.duration(seconds(value, argument), locale)
        "plural" -> plural(value, argument)
        "date" -> date(value, argument)
        "upper" -> value.toString().uppercase(locale)
        "lower" -> value.toString().lowercase(locale)
        else -> null
    }

    private fun number(value: Any?, argument: String?): String {
        val n = value as? Number ?: return value.toString()
        val whole = n is Long || n is Int || n is Short || n is Byte
        val decimals = argument?.toIntOrNull()?.coerceIn(0, MAX_DECIMALS) ?: if (whole) 0 else 2
        return cachedNumberFormat(locale, decimals).format(n)
    }

    private fun seconds(value: Any?, unit: String?): Long {
        val n = (value as? Number)?.toLong() ?: return 0
        return if (unit == "ms") n / 1000 else n
    }

    private fun plural(value: Any?, argument: String?): String {
        if (argument == null) return value.toString()
        val comma = argument.indexOf(',')
        if (comma < 0) return value.toString()
        val n = (value as? Number)?.toDouble() ?: return value.toString()
        return if (n == 1.0) {
            argument.substring(0, comma).trim()
        } else {
            val next = argument.indexOf(',', comma + 1)
            (if (next < 0) argument.substring(comma + 1) else argument.substring(comma + 1, next)).trim()
        }
    }

    private fun date(value: Any?, argument: String?): String {
        val instant = when (value) {
            is Instant -> value
            is Number -> Instant.ofEpochMilli(value.toLong())
            else -> return value.toString()
        }
        return try {
            cachedDateFormatter(locale, argument ?: DEFAULT_DATE_PATTERN).format(instant)
        } catch (e: IllegalArgumentException) {
            value.toString()
        } catch (e: DateTimeException) {
            // A pattern that is fine but cannot print this value, such as a one-character field for the hour 12.
            value.toString()
        }
    }

    private data class NumberKey(val locale: Locale, val decimals: Int)
    private data class DateKey(val locale: Locale, val pattern: String)

    internal companion object {
        const val MAX_DECIMALS = 8
        const val DEFAULT_DATE_PATTERN = "yyyy-MM-dd"
        val MISSING = Any()

        /** `{name}`, `{name|format}` or `{name|format:argument}`. */
        val PATTERN = Regex("""\{([A-Za-z0-9_.]+)(?:\|([a-z]+)(?::([^}]*))?)?\}""")

        private val numberFormats = ThreadLocal.withInitial { HashMap<NumberKey, NumberFormat>(8) }
        private val defaultDateFormatters = ConcurrentHashMap<Locale, DateTimeFormatter>()
        private val customDateFormatters = ConcurrentHashMap<DateKey, DateTimeFormatter>()

        private fun cachedNumberFormat(locale: Locale, decimals: Int): NumberFormat {
            val map = numberFormats.get()
            val key = NumberKey(locale, decimals)
            map[key]?.let { return it }
            val created = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = decimals }
            if (map.size >= 64) map.clear()
            map[key] = created
            return created
        }

        private fun cachedDateFormatter(locale: Locale, pattern: String): DateTimeFormatter {
            if (pattern == DEFAULT_DATE_PATTERN) {
                return defaultDateFormatters.computeIfAbsent(locale) {
                    DateTimeFormatter.ofPattern(DEFAULT_DATE_PATTERN, it).withZone(ZoneOffset.UTC)
                }
            }
            val key = DateKey(locale, pattern)
            customDateFormatters[key]?.let { return it }
            val created = DateTimeFormatter.ofPattern(pattern, locale).withZone(ZoneOffset.UTC)
            if (customDateFormatters.size >= 256) customDateFormatters.clear()
            customDateFormatters[key] = created
            return created
        }
    }
}

/** [message] with [placeholders] filled in, sent as [send] does. */
fun net.kyori.adventure.audience.Audience.send(message: String, placeholders: LocalizedPlaceholders) {
    send(placeholders.fill(message))
}
