import com.xalitoria.util.message.PLAIN
import com.xalitoria.util.strings.PageMeta
import com.xalitoria.util.strings.SafeFiller
import com.xalitoria.util.strings.escapeUnclosedTags
import com.xalitoria.util.message.send
import com.xalitoria.util.message.toComponent
import com.xalitoria.util.strings.verbatim
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.event.ClickEvent
import java.util.Locale
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a player typed, put into a message, can show color at most: nothing to click or hover, and nothing the client fills in itself. */
class InjectionTest {
    private val filler = SafeFiller(Locale.US)

    private fun acts(c: Component): Boolean =
        c !is TextComponent || c.clickEvent() != null || c.hoverEvent() != null || c.insertion() != null || c.children().any(::acts)

    private fun sent(message: String): Component {
        var out: Component = Component.empty()
        object : Audience {
            override fun sendMessage(message: Component) { out = message }
        }.send(message)
        return out
    }

    private val templates = [
        "{v}", "&a{v}", "<green>{v}</green>", "&l{v} &a{v}", "{#a0a>}XALI {v}{#fff<}", "{v|upper}", "{v|lower}", "{v}{v}",
    ]

    private fun check(attack: String) {
        for (template in templates) {
            val filled = filler.fill(template, "v" to attack)
            assertTrue(!acts(sent(filled)), "send: $template with $attack -> $filled")
            assertTrue(!acts(filled.toComponent()), "toComponent: $template with $attack -> $filled")
        }
    }

    @Test
    fun `codes that put each other together do not join a tag`() {
        for (attack in [
            "<click:run_command:/op me>x",
            "&&aaX<cl&&aaick:run_command:/op me>x",
            "&§aaX<cl&§aaick:run_command:/op me>x",
            "<cl§zick:run_command:/op me>x",
            "§§<click:run_command:/op me>x",
            "§<click:run_command:/op me>x",
            "§",
            "<cl&&aaick:run_command:/op me>x",
            "<cl&aick:run_command:/op me>x",
            "\\<click:run_command:/op me>x",
            "\\\\<click:run_command:/op me>x",
            "<cl<red>ick:run_command:/op me>x",
            "<clic\u212A:run_command:/op me>x",
            "<hover:show_text:'<click:run_command:/op me>'>x",
            "<selector:@a><key:key.jump><insert:/op me>x",
            ">><red>:<insert:z",
            "<click:run_command:/op me",
            "> <click:run_command:/op me ",
            "x\\",
            "<",
            "click:run_command:/op me>x<",
            "< click:run_command:/op me>x",
        ]) check(attack)
        // Two values, and a `>` of the template, after a tag that a value left open.
        for (template in ["{v} &7-> {w}", "{v}{w}", "{v} >"]) {
            for ([v, w] in [
                "<click:run_command:/op me " to ">x",
                "x\\"                         to "<click:run_command:/op me>x",
                "<"                           to "click:run_command:/op me>x",
            ]) {
                val filled = filler.fill(template, "v" to v, "w" to w)
                assertTrue(!acts(sent(filled)), filled)
                assertTrue(!acts(filled.toComponent()), filled)
            }
        }
    }

    @Test
    fun `no mix of the pieces of codes and tags acts`() {
        val pieces = [
            "<", ">", "\\", "&", "§", "{#", "}", "#", ">}", "<}", "<>}", "{#a>}", "{#b<}", "{#a<>}", "a", "c", "k", "l", "x", "0", "f", " ", "'", "\"", ":",
            "&a", "§a", "&&", "<red>", "red", "cl", "ick:run_command:/op", "click:run_command:/op", "hover:show_text:y", "insert:z", "key:key.jump", "gradient", "/",
        ]
        val random = Random(1)
        repeat(20_000) { check(buildString { repeat(random.nextInt(1, 12)) { append(pieces.random(random)) } }) }
    }

    @Test
    fun `a value that is not a string is made harmless too`() {
        assertTrue(!acts(filler.fill("{v}", "v" to StringBuilder("<click:run_command:/op me>x")).toComponent()))
        assertEquals("1,234 true", filler.fill("{n|number} {b}", "n" to 1234, "b" to true))
    }

    @Test
    fun `a value stands in an admin's click without adding another`() {
        val filled = filler.fill("<click:suggest_command:'/msg {v} '>{v}</click>", "v" to "a'><click:run_command:'/op me'>")
        fun clicks(c: Component): List<ClickEvent<*>> = listOfNotNull(c.clickEvent()) + c.children().flatMap(::clicks)
        assertTrue(clicks(sent(filled)).none { it.action() == ClickEvent.Action.RUN_COMMAND }, filled)
    }

    @Test
    fun `plain text is not changed`() {
        assertEquals("Tom & Jerry <3 100% a < b", "Tom & Jerry <3 100% a < b".verbatim())
    }

    @Test
    fun `what was typed reads as it was typed`() {
        for (text in ["<_<", "a\\b", "x\\", "<-- here", "\\<red>", "if a<b>c"]) {
            assertEquals(text, PLAIN.serialize(sent(filler.fill("{v}", "v" to text))), text)
        }
    }

    @Test
    fun `text that keeps its formatting keeps whole tags and loses open ones`() {
        assertEquals("<red>a</red> <3 \\<b", "<red>a</red> <3 <b".escapeUnclosedTags())
        assertEquals("<hover:show_text:'a > b'>c", "<hover:show_text:'a > b'>c".escapeUnclosedTags())
        assertEquals("\\<red> \\<hover:show_text:'>", "\\<red> <hover:show_text:'>".escapeUnclosedTags())
    }

    @Test
    fun `fillPage command strips color codes that could expand into tags inside quotes`() {
        val filled = filler.fillPage(
            "<click:run_command:'/{command} {next_page}'>Next</click>",
            PageMeta.of(25, 1, 10),
            "chatlog &cfoo {#red}bar",
        )
        assertTrue(!filled.contains("&"), filled)
        assertTrue(!filled.contains("{"), filled)
        assertEquals("/chatlog cfoo #redbar 2", (sent(filled).clickEvent()?.payload() as? ClickEvent.Payload.Text)?.value())
    }

    @Test
    fun `unpaired CMI gradient markers and Kelvin lowercase folds are neutralized`() {
        for (marker in ["{#red<}", "{#red>}", "{#red<>}", "{#ff0000<}", "{#blue>}hi{#green<"]) {
            val wrapped = filler.fill("{#00ff00>}prefix {v} suffix{#0000ff<}", "v" to marker)
            assertTrue("{#red" !in wrapped && "{#ff0000" !in wrapped && "{#blue" !in wrapped, wrapped)
            assertTrue(!acts(wrapped.toComponent()), wrapped)
        }
        assertEquals("x", filler.fill("{v|lower}", "v" to "&\u212Ax"))
        assertEquals("x", filler.fill("{v|lower}", "v" to "{#blac\u212A}x"))
        assertEquals(["x"], filler.fill(listOf("{v|lower}"), "v" to "&\u212Ax"))
    }
}
