import com.xalitoria.util.time.Period
import com.xalitoria.util.time.PeriodClock
import com.xalitoria.util.time.Snapshot
import com.xalitoria.util.time.Window
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Periods {
    private val utc = PeriodClock(ZoneOffset.UTC, DayOfWeek.MONDAY)

    private fun at(zone: ZoneId, text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun String.utc() = at(ZoneOffset.UTC, this)

    @Test
    fun `a calendar day is the day of the clock, from midnight to midnight`() {
        val window = utc.window(Period.DAY, "2026-06-17T15:30:00".utc())
        assertEquals("2026-06-17T00:00:00".utc(), window.from)
        assertEquals("2026-06-18T00:00:00".utc(), window.until)
    }

    @Test
    fun `a calendar week begins on the first day of the week, so week 25 of 2026 is Monday June 15`() {
        // 2026-06-17 is a Wednesday, in ISO week 25.
        val monday = utc.window(Period.WEEK, "2026-06-17T15:30:00".utc())
        assertEquals("2026-06-15T00:00:00".utc(), monday.from)
        assertEquals("2026-06-22T00:00:00".utc(), monday.until)
        val sunday = PeriodClock(ZoneOffset.UTC, DayOfWeek.SUNDAY).window(Period.WEEK, "2026-06-17T15:30:00".utc())
        assertEquals("2026-06-14T00:00:00".utc(), sunday.from)
        // The first day of the week itself is in its own week.
        assertEquals("2026-06-15T00:00:00".utc(), utc.window(Period.WEEK, "2026-06-15T00:00:00".utc()).from)
        assertEquals("2026-06-15T00:00:00".utc(), utc.window(Period.WEEK, "2026-06-21T23:59:59".utc()).from)
    }

    @Test
    fun `a week goes over the end of the month and of the year`() {
        // 2026-12-31 is a Thursday; its week began on Monday December 28 and ends on January 4, 2027.
        val window = utc.window(Period.WEEK, "2026-12-31T10:00:00".utc())
        assertEquals("2026-12-28T00:00:00".utc(), window.from)
        assertEquals("2027-01-04T00:00:00".utc(), window.until)
    }

    @Test
    fun `a calendar month and a year`() {
        val now = "2026-02-10T12:00:00".utc()
        assertEquals(Window("2026-02-01T00:00:00".utc(), "2026-03-01T00:00:00".utc()), utc.window(Period.MONTH, now))
        assertEquals(Window("2026-01-01T00:00:00".utc(), "2027-01-01T00:00:00".utc()), utc.window(Period.YEAR, now))
        val leap = "2028-02-29T23:59:59".utc()
        assertEquals("2028-03-01T00:00:00".utc(), utc.window(Period.MONTH, leap).until)
    }

    @Test
    fun `the clock is the server's, so the day changes at its midnight and not at UTC's`() {
        val tokyoZone = ZoneId.of("Asia/Tokyo")
        val tokyo = PeriodClock(tokyoZone)
        // 16:30 UTC on the 17th is 01:30 on the 18th in Tokyo.
        val now = "2026-06-17T16:30:00".utc()
        assertEquals(at(tokyoZone, "2026-06-18T00:00:00"), tokyo.window(Period.DAY, now).from)
        assertEquals("2026-06-17T00:00:00".utc(), utc.window(Period.DAY, now).from)
    }

    @Test
    fun `a day is 23 hours long where the clocks go forward, and 25 where they go back`() {
        val paris = ZoneId.of("Europe/Paris")
        val clock = PeriodClock(paris)
        val spring = clock.window(Period.DAY, at(paris, "2026-03-29T12:00:00"))
        assertEquals(23 * 3_600_000L, spring.until - spring.from)
        val autumn = clock.window(Period.DAY, at(paris, "2026-10-25T12:00:00"))
        assertEquals(25 * 3_600_000L, autumn.until - autumn.from)
    }

    @Test
    fun `a zone with a half hour offset has its days on its half hours`() {
        val india = ZoneId.of("Asia/Kolkata")
        val window = PeriodClock(india).window(Period.DAY, at(india, "2026-06-17T09:00:00"))
        assertEquals(at(india, "2026-06-17T00:00:00"), window.from)
        assertEquals(0L, window.from % (15 * 60_000L), "slots of 15 minutes line up with every zone's midnight")
    }

    @Test
    fun `a rolling period ends now and has no end of its own`() {
        val now = "2026-06-17T15:30:00".utc()
        assertEquals(Window(now - 24 * 3_600_000L, Long.MAX_VALUE), utc.window(Period.ROLLING_DAY, now))
        assertEquals(now - 7 * 86_400_000L, utc.window(Period.ROLLING_WEEK, now).from)
        assertEquals(now - 30 * 86_400_000L, utc.window(Period.ROLLING_MONTH, now).from)
        assertEquals(now - 365 * 86_400_000L, utc.window(Period.ROLLING_YEAR, now).from)
        assertEquals(Window.ALL, utc.window(Period.ALL, now))
        assertTrue(now in utc.window(Period.ROLLING_DAY, now))
        assertFalse(now - 25 * 3_600_000L in utc.window(Period.ROLLING_DAY, now))
    }

    @Test
    fun `a window includes its start and leaves out its end`() {
        val window = utc.window(Period.DAY, "2026-06-17T15:30:00".utc())
        assertTrue(window.from in window)
        assertFalse(window.until in window)
        assertTrue(window.until - 1 in window)
        assertFalse(window.from - 1 in window)
    }

    @Test
    fun `the next boundary is the next midnight`() {
        assertEquals("2026-06-18T00:00:00".utc(), utc.nextBoundary("2026-06-17T23:59:59".utc()))
        assertEquals("2026-06-18T00:00:00".utc(), utc.nextBoundary("2026-06-17T00:00:00".utc()))
    }

    @Test
    fun `days are counted on the clock`() {
        assertEquals(0, utc.dayOf(0))
        assertEquals(0, utc.dayOf(86_400_000L - 1))
        assertEquals(1, utc.dayOf(86_400_000L))
        assertEquals(-1, utc.dayOf(-1))
        val kolkata = PeriodClock(ZoneId.of("Asia/Kolkata"))
        // 20:00 UTC is already the next day in India.
        assertEquals(1, kolkata.dayOf(20 * 3_600_000L))
        assertEquals(kolkata.dayOf(123_456_789_000L), kolkata.dayOf(kolkata.startOf(kolkata.dayOf(123_456_789_000L))))
    }

    @Test
    fun `a period is found by its key or its name, and taken off the front of a placeholder`() {
        assertEquals(Period.ROLLING_WEEK, Period.parse("rolling_week"))
        assertEquals(Period.ROLLING_WEEK, Period.parse("ROLLING_WEEK"))
        assertEquals(Period.YEAR, Period.parse("Year"))
        assertNull(Period.parse("fortnight"))
        assertEquals(Period.Split(Period.ROLLING_WEEK, "3_name"), Period.split("rolling_week_3_name"))
        assertEquals(Period.Split(Period.WEEK, "3_name"), Period.split("WEEK_3_name"))
        assertEquals(Period.Split(Period.YEAR, ""), Period.split("year"))
        assertNull(Period.split("3_name"), "a placeholder with no period is the caller's to read")
        assertNull(Period.split("daylight_1"), "whole keys, not the start of a word")
    }

    @Test
    fun `the settings of a file make a clock, and name the one that is wrong`() {
        val clock = PeriodClock.of("Europe/Paris", "Sunday")
        assertEquals(ZoneId.of("Europe/Paris"), clock.zone)
        assertEquals(DayOfWeek.SUNDAY, clock.firstDayOfWeek)
        assertEquals(ZoneId.systemDefault(), PeriodClock.of("", "monday").zone)
        assertTrue(
            assertFailsWith<IllegalArgumentException> { PeriodClock.of("Mars/Olympus", "monday", "top") }.message!!.startsWith("top.time-zone")
        )
        assertTrue(
            assertFailsWith<IllegalArgumentException> { PeriodClock.of("", "someday") }.message!!.contains("leaderboard.week-starts-on")
        )
    }

    @Test
    fun `a board whose calendar period ended shows nothing until it is read again`() {
        val day = utc.window(Period.DAY, "2026-06-17T15:30:00".utc())
        val board = Snapshot(day, ["Alice"])
        assertEquals(["Alice"], board.at("2026-06-17T23:59:59".utc()))
        assertEquals(emptyList(), board.at("2026-06-18T00:00:00".utc()))
        val rolling = Snapshot(utc.window(Period.ROLLING_DAY, 1_000), ["Alice"])
        assertEquals(["Alice"], rolling.at(Long.MAX_VALUE - 1), "a rolling board does not end")
        assertEquals(emptyList(), board.at("2026-06-16T23:59:59".utc()), "and a clock set back to before the window shows nothing")
        assertEquals(["Alice"], board.at("2026-06-17T00:00:00".utc()), "the first moment of the window is in it")
    }
}
