import com.xalitoria.util.strings.CommandMessages
import com.xalitoria.util.strings.Heading
import com.xalitoria.util.strings.PeriodLabels
import com.xalitoria.util.strings.SafeFiller
import com.xalitoria.util.strings.TimeUnitLabels
import com.xalitoria.util.strings.TimeWords
import com.xalitoria.util.strings.ValidationMessages
import com.xalitoria.util.strings.formatArgs
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class StringsTest {
    @Test
    fun `heading constants assemble standard plugin header`() {
        val compiled = "${Heading.PREFIX}TAGS${Heading.SUFFIX}"
        assertEquals("{#a0a>}&lXALI{#fff<}&f&lTAGS &7>", compiled)
        assertEquals(compiled, Heading.of("TAGS"))
    }

    @Test
    fun `command messages fill placeholders safely`() {
        val filler = SafeFiller(Locale.US)
        assertEquals("No player called Steve has joined.", filler.fill(CommandMessages.PLAYER_NOT_FOUND, "player" to "Steve"))
        assertEquals("The configuration was not reloaded: bad yaml", filler.fill(CommandMessages.RELOAD_FAIL, "reason" to "bad yaml"))
        assertEquals("There is no menu main. The menus: hub, list.", filler.fill(CommandMessages.MENUS_UNKNOWN, "menu" to "main", "available" to "hub, list"))
        assertEquals("Debug logging is on.", CommandMessages.DEBUG_ON)
        assertEquals("Debug logging is off.", CommandMessages.DEBUG_OFF)
        assertEquals("&dHELP", CommandMessages.HELP_TITLE)
        assertEquals("&8- &7none", CommandMessages.NONE_ITEM)
    }

    @Test
    fun `time words defaults match compile-time unit labels`() {
        val words = TimeWords()
        assertEquals(TimeUnitLabels.DAY, words.day)
        assertEquals(TimeUnitLabels.DAYS, words.days)
        assertEquals(TimeUnitLabels.HOUR, words.hour)
        assertEquals(TimeUnitLabels.HOURS, words.hours)
        assertEquals(TimeUnitLabels.MINUTE, words.minute)
        assertEquals(TimeUnitLabels.MINUTES, words.minutes)
        assertEquals(TimeUnitLabels.SECOND, words.second)
        assertEquals(TimeUnitLabels.SECONDS, words.seconds)
        assertEquals(TimeUnitLabels.SEPARATOR, words.separator)
    }

    @Test
    fun `period labels and validation messages are non-empty English strings`() {
        assertEquals("today", PeriodLabels.DAY)
        assertEquals("of all time", PeriodLabels.ALL)
        assertEquals("perPage must be greater than 0", ValidationMessages.PER_PAGE_POSITIVE)
        assertEquals("database.remote.port must be between 1 and 65535", ValidationMessages.REMOTE_PORT_RANGE)
        assertEquals("database.remote.host contains invalid characters", ValidationMessages.REMOTE_HOST_INVALID)
        assertEquals("database.remote.database contains invalid characters", ValidationMessages.REMOTE_DATABASE_INVALID)
        assertEquals("a=1 b=2", "a={0} b={1}".formatArgs(1, 2))
    }
}
