package com.xalitoria.util.time

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * The stretches of time a leaderboard is made over. The calendar ones ([DAY], [WEEK], [MONTH], [YEAR]) are the current day, week, month
 * or year of the server's clock, so they start over at midnight, at the first day of the week and so on. The rolling ones
 * ([ROLLING_DAY], [ROLLING_WEEK], [ROLLING_MONTH], [ROLLING_YEAR]) are the last 24 hours, 7, 30 and 365 days, ending now. [ALL] is
 * everything.
 *
 * [key] is the word a placeholder, a command and a configuration file use: `day`, `rolling_week`, `all`.
 */
enum class Period(val key: String, val rolling: Boolean = false, val millis: Long = 0) {
    DAY("day"),
    WEEK("week"),
    MONTH("month"),
    YEAR("year"),
    ROLLING_DAY("rolling_day", true, 24 * HOUR),
    ROLLING_WEEK("rolling_week", true, 7 * 24 * HOUR),
    ROLLING_MONTH("rolling_month", true, 30 * 24 * HOUR),
    ROLLING_YEAR("rolling_year", true, 365 * 24 * HOUR),
    ALL("all");

    private val keyPrefix = "${key}_"

    /** What a [Period] and its remainder are, when [Period.split] takes a period off the front of a placeholder. */
    data class Split(val period: Period, val rest: String)

    companion object {
        /** The period called [text] (its key or its name, in any case), or null. */
        fun parse(text: String): Period? = entries.firstOrNull { it.key.equals(text, true) || it.name.equals(text, true) }

        /**
         * Takes the period off the front of [text]: `rolling_week_3_name` is [ROLLING_WEEK] and `3_name`, and `week` is [WEEK] and an
         * empty rest. Null when [text] does not begin with one. Keys have underscores, so this reads whole keys, not words.
         */
        fun split(text: String): Split? {
            val lower = text.lowercase(Locale.ROOT)
            for (entry in entries) {
                if (lower == entry.key) return Split(entry, "")
                if (lower.startsWith(entry.keyPrefix)) return Split(entry, lower.substring(entry.keyPrefix.length))
            }
            return null
        }
    }
}

private const val HOUR = 3_600_000L

/**
 * The time a leaderboard counts: [from] (included) to [until] (not included), milliseconds since the epoch. A calendar period ends
 * where the next one begins. A rolling period or [ALL] has no end, which is [Long.MAX_VALUE], since what happened is all in the past.
 */
data class Window(val from: Long, val until: Long) {
    operator fun contains(at: Long) = at in from until until

    /** Whether [now] is past the end of it: what was read for this window is of a period that is over. */
    fun isOver(now: Long) = now >= until

    companion object {
        val ALL = Window(Long.MIN_VALUE, Long.MAX_VALUE)
    }
}

/**
 * Works out the [Window] of a [Period] on a clock: the server's by default, in its time zone and with the week beginning on
 * [firstDayOfWeek]. A day is a calendar day there, so it may be 23 or 25 hours long where the clocks change.
 */
class PeriodClock(val zone: ZoneId = ZoneId.systemDefault(), val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY) {
    /** The window of [period] as of [now] (milliseconds since the epoch). */
    fun window(period: Period, now: Long = System.currentTimeMillis()): Window {
        if (period == Period.ALL) return Window.ALL
        if (period.rolling) return Window(now - period.millis, Long.MAX_VALUE)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val [first, next] = when (period) {
            Period.DAY -> today to today.plusDays(1)
            Period.WEEK -> today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)).let { it to it.plusWeeks(1) }
            Period.MONTH -> today.withDayOfMonth(1).let { it to it.plusMonths(1) }
            else -> today.withDayOfYear(1).let { it to it.plusYears(1) }
        }
        return Window(first.atStartOfDay(zone).toInstant().toEpochMilli(), next.atStartOfDay(zone).toInstant().toEpochMilli())
    }

    /** The first moment after [now] at which a calendar period ends, which is midnight: when a board that is kept has to be read again. */
    fun nextBoundary(now: Long = System.currentTimeMillis()): Long = window(Period.DAY, now).until

    /** The calendar day [at] falls on in this clock, as days since 1970-01-01. */
    fun dayOf(at: Long): Long = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toEpochDay()

    /** The moment the calendar day [day] (as [dayOf] gives it) begins. */
    fun startOf(day: Long): Long = java.time.LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant().toEpochMilli()

    companion object {
        /**
         * The clock for the settings of a configuration file: [zone] is a time zone id such as `Europe/Paris` or blank for the server's
         * own, and [weekStartsOn] a day of the week. [key] names the setting in the error when one is wrong.
         */
        fun of(zone: String, weekStartsOn: String, key: String = "leaderboard"): PeriodClock {
            val id = if (zone.isBlank()) ZoneId.systemDefault() else try {
                ZoneId.of(zone.trim())
            } catch (e: DateTimeException) {
                throw IllegalArgumentException("$key.time-zone is not a time zone: '$zone' (for example Europe/Paris, or leave it empty for the server's)", e)
            }
            val day = DayOfWeek.entries.firstOrNull { it.name.equals(weekStartsOn.trim(), true) }
                ?: throw IllegalArgumentException("$key.week-starts-on must be a day of the week such as monday or sunday, not '$weekStartsOn'")
            return PeriodClock(id, day)
        }
    }
}

/**
 * A leaderboard as it was read: the [window] it was read for and what it [entries] were. A board that is kept in memory is read
 * every so often, so [at] answers nothing for a calendar period that ended meanwhile (yesterday's top is not today's) until it is read again, and
 * nothing when the clock is set back to before the window began.
 */
class Snapshot<T>(val window: Window, val entries: List<T>) {
    /** The entries if the window holds [now] (it has begun and is not over), else nothing. */
    fun at(now: Long = System.currentTimeMillis()): List<T> = if (now in window) entries else listOf()
}
