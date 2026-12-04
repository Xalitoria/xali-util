import com.xalitoria.util.message.SafeFiller
import com.xalitoria.util.message.verbatim
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Text that players typed never reaches a message as something MiniMessage would run. */
class SafeFillerTest {
    private val filler = SafeFiller(Locale.US)
    private val attack = "<click:run_command:/op me>click</click>"

    @Test
    fun `text values are made verbatim`() {
        val text = filler.fill("Item: {item}", "item" to attack)
        assertEquals("Item: ${attack.verbatim()}", text)
        assertFalse(text.contains("Item: $attack"))
    }

    @Test
    fun `numbers are not text and are written by the language`() {
        assertEquals("Price: 1,234", filler.fill("Price: {price|number}", "price" to 1234))
    }

    @Test
    fun `every line of a list is filled`() {
        assertEquals(listOf("a ${"x<b>".verbatim()}", "b ${"x<b>".verbatim()}"), filler.fill(listOf("a {v}", "b {v}"), "v" to "x<b>"))
    }

    @Test
    fun `a name left out keeps the admin's formatting while the others are still made verbatim`() {
        val text = filler.fillExcept("{display} by {player}", setOf("display"), "display" to "<red>Rare", "player" to attack)
        assertEquals("<red>Rare by ${attack.verbatim()}", text)
    }

    @Test
    fun `a name that has no value is left as written`() {
        assertEquals("{0} and {missing}", filler.fill("{0} and {missing}"))
    }
}
