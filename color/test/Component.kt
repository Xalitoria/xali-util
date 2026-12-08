import com.xalitoria.util.color.componentColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ComponentColors {
    private val clear = "<!obf><!b><!st><!u><!i>"

    @Test
    fun `a color ends the decorations before it`() {
        assertEquals("<b>bold $clear<red>plain", "&lbold &cplain".componentColors())
        assertEquals("<b>bold $clear<color:#FF0000>plain", "&lbold &#ff0000plain".componentColors())
        assertEquals("<b>bold $clear<color:#ff0000>plain", "&lbold &x&f&f&0&0&0&0plain".componentColors())
        assertEquals("<b>bold $clear<color:#FF0000>plain", "&lbold {#red}plain".componentColors())
    }

    @Test
    fun `no color or reset emits reset, which would close an open tag`() {
        val open = "<click:open_url:'https://example.com'>"
        for (colors in listOf("&b&lA &9&lB", "&#ff0000A &#0000ffB", "{#red}A {#blue}B", "&x&f&f&0&0&0&0A &x&0&0&f&f&0&0B", "{#a0a>}AB{#fff<}", "&aA&r", "§aA§r")) {
            val out = "$open$colors</click>".componentColors()
            assertFalse("<reset>" in out, "$colors became $out")
            assertTrue(out.startsWith(open) && out.endsWith("</click>"), out)
        }
    }

    @Test
    fun `reset clears decorations and restores white without closing open tags`() {
        assertEquals("<b>bold $clear<white>plain", "&lbold &rplain".componentColors())
        assertEquals("<b>bold $clear<white>plain", "§lbold §rplain".componentColors())
    }

    @Test
    fun `a gradient is one color per character`() {
        val out = "{#a0a>}ab{#fff<}".componentColors()
        assertEquals(2, Regex("<color:#").findAll(out).count(), out)
        assertEquals(2, Regex(Regex.escape(clear)).findAll(out).count(), out)
    }
}
