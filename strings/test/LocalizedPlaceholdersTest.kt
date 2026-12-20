import com.xalitoria.util.strings.LocalizedPlaceholders
import com.xalitoria.util.strings.TimeWords
import com.xalitoria.util.strings.formatArgs
import com.xalitoria.util.strings.localeOf
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class LocalizedPlaceholdersTest {
    private val english = LocalizedPlaceholders(localeOf("en-us"))
    private val german = LocalizedPlaceholders(
        localeOf("de_DE"),
        TimeWords(
            day = "Tag",
            days = "Tage",
            hour = "Stunde",
            hours = "Stunden",
            minute = "Minute",
            minutes = "Minuten",
            second = "Sekunde",
            seconds = "Sekunden",
            separator = ", ",
        ),
    )

    @Test
    fun `names are filled in and unknown ones are left as they are`() {
        val text = english.with("player", "Steve").fill("{player} has {0} and {other}")
        assertEquals("Steve has {0} and {other}", text)
        // The positional ones still work on what is left.
        assertEquals("Steve has 5 and {other}", text.formatArgs(5))
    }

    @Test
    fun `numbers are written the way the locale writes them`() {
        assertEquals("1,234,567", english.with("n", 1234567L).fill("{n|number}"))
        assertEquals("1.234.567", german.with("n", 1234567L).fill("{n|number}"))
        assertEquals("1.234,57", german.with("n", 1234.567).fill("{n|number}"))
        assertEquals("1,234.6", english.with("n", 1234.567).fill("{n|number:1}"))
    }

    @Test
    fun `lengths of time use the words of the language`() {
        assertEquals("1 hour 5 minutes", english.with("t", 3900L).fill("{t|duration}"))
        assertEquals("1 Stunde, 5 Minuten", german.with("t", 3900L).fill("{t|duration}"))
        assertEquals("2 hours", english.with("t", 7_200_000L).fill("{t|duration:ms}"))
        assertEquals("0 seconds", english.with("t", -4L).fill("{t|duration}"))
        assertEquals("not-a-number", english.with("t", "not-a-number").fill("{t|duration}"))
    }

    @Test
    fun `a template picks its own plural, so a translation can reorder it`() {
        assertEquals("1 point", english.with("n", 1).fill("{n} {n|plural:point,points}"))
        assertEquals("3 points", english.with("n", 3).fill("{n} {n|plural:point,points}"))
        assertEquals("0 Punkte", german.with("n", 0).fill("{n} {n|plural:Punkt,Punkte}"))
    }

    @Test
    fun `dates are in UTC in the locale's names`() {
        assertEquals("1970-01-02", english.with("d", 86_400_000L).fill("{d|date}"))
        assertEquals("Jan 2, 1970", english.with("d", 86_400_000L).fill("{d|date:MMM d, yyyy}"))
        assertEquals("02.01.1970", german.with("d", 86_400_000L).fill("{d|date:dd.MM.yyyy}"))
        // A pattern that is not one leaves the value as it is.
        assertEquals("86400000", english.with("d", 86_400_000L).fill("{d|date:bbbbbbbbbb}"))
        // A pattern that is fine but cannot print the value (a one-character field for the hour 12) does the same.
        assertEquals("43200000", english.with("d", 43_200_000L).fill("{d|date:pH}"))
    }

    @Test
    fun `case follows the locale and an unknown format is left alone`() {
        assertEquals("STEVE steve", english.with("n", "Steve").fill("{n|upper} {n|lower}"))
        assertEquals("{n|bogus}", english.with("n", 1).fill("{n|bogus}"))
        assertEquals("I", LocalizedPlaceholders(Locale.ROOT).with("n", "i").fill("{n|upper}"))
    }

    @Test
    fun `a prefix puts the names under it, as Placeholderable asks`() {
        assertEquals("Steve {name}", english.with("name", "Steve").setPlaceholders("{player_name} {name}", "player_"))
    }

    @Test
    fun `the words of a time are the same wherever it is written`() {
        val words = TimeWords()
        assertEquals("0 seconds", words.duration(0))
        assertEquals("1 second", words.duration(1))
        assertEquals("1 day 1 hour 1 minute 1 second", words.duration(90_061))
        assertEquals("1,234 days", words.duration(1234L * 86_400, Locale.US, grouping = true))
    }
}
