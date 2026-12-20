import com.xalitoria.util.strings.PageMeta
import com.xalitoria.util.strings.Pager
import com.xalitoria.util.strings.SafeFiller
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PageMetaTest {
    private val filler = SafeFiller(Locale.US)

    @Test
    fun `a page is counted from the number of elements`() {
        assertEquals(PageMeta(2, 5, 10, 42), PageMeta.of(42, 2, 10))
        assertEquals(PageMeta(1, 1, 10, 0), PageMeta.of(0, 3, 10))
        assertEquals(PageMeta(5, 5, 10, 42), PageMeta.of(42, 99, 10))
        assertEquals(PageMeta(1, 5, 10, 42), PageMeta.of(42, -4, 10))
        assertEquals(40, PageMeta.of(42, 5, 10).offset)
        assertFailsWith<IllegalArgumentException> { PageMeta.of(1, 1, 0) }
    }

    @Test
    fun `a pager and its meta fill the same names`() {
        val pager = Pager(2, 2, "a", "b", "c", "d", "e")
        val template = "{previous_page} {current_page} {next_page} {last_page} {per_page} {elements}"
        assertEquals(pager.setPlaceholders(template), PageMeta.of(pager).setPlaceholders(template))
        assertEquals("1 2 3 3 2 5", PageMeta.of(pager).setPlaceholders(template))
    }

    @Test
    fun `the next page of the last one and the previous of the first stay in the list`() {
        val only = PageMeta.of(3, 1, 10)
        assertEquals(1, only.previousPage)
        assertEquals(1, only.nextPage)
    }

    @Test
    fun `a header takes the page, the command and its own values`() {
        val text = filler.fillPage(
            "{player}: {current_page}/{last_page} of {elements|number} <click:run_command:'/{command} {next_page}'>",
            PageMeta.of(12_000, 1, 10),
            "top week",
            "player" to "Steve",
        )
        assertEquals("Steve: 1/1200 of 12,000 <click:run_command:'/top week 2'>", text)
    }

    @Test
    fun `a command cannot end the quoted argument it stands in`() {
        assertEquals(
            "'/log aclick:run_command:/op me'",
            filler.fillPage("'/{command}'", PageMeta.of(1, 1, 1), "log a'\"><click:run_command:'/op me\\\n"),
        )
    }

    @Test
    fun `values named as formatted keep their colors`() {
        assertEquals("<red>Rare 1", filler.fillPageExcept("{name} {current_page}", setOf("name"), PageMeta.of(1, 1, 1), "x", "name" to "<red>Rare"))
    }

    @Test
    fun `large counts do not overflow and pager clamps out-of-range currentPage`() {
        assertEquals(Int.MAX_VALUE, PageMeta.of(Long.MAX_VALUE, 1, 10).lastPage)
        val pager = Pager(perPage = 2, currentPage = 99, "a", "b", "c")
        assertEquals("1 2 2 2", pager.setPlaceholders("{previous_page} {current_page} {next_page} {last_page}"))
    }
}
