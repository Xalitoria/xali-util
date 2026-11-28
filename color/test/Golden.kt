import com.xalitoria.util.color.*
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * Pins what every conversion does to a corpus of strings, so a restructure can't change it by accident. The expected
 * output is in `test/golden.txt`, written from the code as it was before the restructure: when a difference is wanted,
 * run the tests with `XALI_GOLDEN=update`, read the diff of `golden.txt` and commit it with the change that caused it.
 *
 * Only [operations] knows the API. Their names are `<format>.<mode>`, so they stay the same when the functions behind
 * them are renamed or moved: a conversion that throws is pinned as `!<exception>`.
 */
class Golden {
    private val file = File("test/golden.txt")

    private val operations: Map<String, (String) -> String> = linkedMapOf(
        "all.legacy" to { it.applyColors() },
        "all.legacy.minified" to { it.applyColors(true) },
        "all.component" to { it.componentColors() },
        "all.strip" to { it.stripColors() },
        "styling.strip" to { it.stripStyling() },
        "color.legacy" to { it.applyColorCodes() },
        "color.component" to { it.componentColorCodes() },
        "color.strip" to { it.stripColorCodes() },
        "decor.legacy" to { it.applyDecorCodes() },
        "decor.component" to { it.componentDecorCodes() },
        "decor.strip" to { it.stripDecorCodes() },
        "colorAndDecor.legacy" to { it.applyColorsAndDecor() },
        "hex.legacy" to { it.applyHexCodes() },
        "hex.component" to { it.componentHexCodes() },
        "hex.strip" to { it.stripHexCodes() },
        "bukkit.legacy" to { it.applyBukkitColors() },
        "bukkit.component" to { it.componentBukkitCodes() },
        "bukkit.strip" to { it.stripBukkitHexCodes() },
        "bukkit.withCodes.strip" to { it.stripBukkitCodes() },
        "mojang.strip" to { it.stripMojangCodes() },
        "named.legacy" to { it.applyNamedColors() },
        "named.component" to { it.componentNamedColors() },
        "named.strip" to { it.stripNamedColors() },
        "cmi.legacy" to { it.applyCmiGradients() },
        "cmi.component" to { it.componentCmiGradients() },
        "cmi.strip" to { it.stripCmiGradients() },
        "cmi.separators" to { it.expandCmiGradientSeparators() },
        "cmi.unescape" to { it.unescapeGradients() },
        "gradient.red.blue" to { it.gradient(Color[ "ff0000" ]!!, Color[ "0000ff" ]!!) },
        "minify" to { it.minifyColors() },
        "ansi" to { it.codesToAnsi() },
    )

    private val corpus: List<String> = [
        // nothing to convert
        "", " ", "plain text", "line one\nline two", "100% <3 & more", "unicode: \u00e9\u00e8 \u2603 \ud83d\ude00",
        // legacy codes, one at a time
        "&cred", "&Cupper", "&0&1&2&3&4&5&6&7&8&9&a&b&c&d&e&f", "&k&l&m&n&o&r", "&Lupper &Rreset", "&c", "&l", "&r",
        "a&", "&", "&&c", "&z&-", "& c", "&cc&cc",
        // hex
        "&#ff0000red", "&#f00short", "&#FFFupper", "&#12 &#1234 &#12345 &#1234567", "&#gg0000", "&#00ff88green &#0000ffblue",
        // bukkit and mojang
        "&x&f&f&0&0&0&0bukkit", "&x&f&0&0short", "&x&f&f&0&0&0 &x&g&0&0", "&x&F&F&0&0&0&0upper",
        "\u00a7cmojang", "\u00a7x\u00a7f\u00a7f\u00a70\u00a70\u00a70\u00a70mojang hex", "\u00a7l\u00a7cA\u00a7rB", "\u00a7", "\u00a7zz",
        // named colors
        "{#red}red", "{#RED}upper", "{#nonsense}unknown", "{#ff0000}hex name", "{#abc}short", "{#ab}too short", "{#blue}{#green}two",
        "{#ansi_red}ansi", "{#light_purple}purple",
        // gradients
        "{#red>}fade{#blue<}", "{#red>}a{#blue<}", "{#red>}{#blue<}", "{#red>}ab{#blue<}", "{#red>}fade{#red<}",
        "{#red>}fa\nde{#blue<}", "{#red>}&lfade{#blue<}", "&l{#red>}fade{#blue<}", "{#red>}f&lad&re{#blue<}",
        "{#red>}<bold>ab</bold>{#blue<}", "{#red>}a\\<b{#blue<}", "{#red>}a\\<b{#blue<>}c{#green<}",
        "{#red>}a{#blue<>}b{#green<}", "&l{#red>}a{#blue<>}b{#green<}", "{#nonsense>}x{#blue<}", "{#red>}x{#nonsense<}",
        "{#red>}unterminated", "before {#red>}mid{#blue<} after", "{#red>}one{#blue<} {#green>}two{#gold<}",
        // combinations
        "&lbold &cplain", "&c&lA&rB", "&a&b&c", "&c &l &a text", "&c&lA &9&lB", "&l&c&n&mtext", "&n  &mgap  &ltext",
        "&cred &#00ff88green &x&0&0&f&f&0&0bukkit {#gold}named \u00a7ctail",
        "&c\n&a\n", "&c&l&r&a", "&a&a&a", "&c  &c", "&l&l&a&a", "&f&r&f", "&4a&4b",
        // MiniMessage and escapes in the input
        "<bold>&cA</bold>", "<click:open_url:'https://example.com'>&b&lClick &9&lHere</click>",
        "<gradient:red:blue>&lA</gradient>", "\\<bold> &c<red>", "&c<", "<&c>", "a < b > c",
        // links, for the console
        "[text](https://example.com)", "&c[&ltext](https://example.com) &ra", "[a](b) [c](d)", "[broken](",
        // longer
        "&6&lWelcome &7to &e&nthe server&r! &#00ff88Enjoy {#red>}your stay{#blue<} &x&f&f&0&0&0&0here\u00a7r.",
    ]

    private fun run(operation: (String) -> String, input: String): String =
        try { operation(input) } catch (e: Throwable) { "!" + e.javaClass.simpleName }

    /** Lone surrogates, which a conversion can leave when it splits an emoji, can't be written as UTF-8, so they are `\uXXXX`. */
    private fun escape(text: String) = buildString {
        for (c in text) when {
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            Character.isSurrogate(c) -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }

    private fun unescape(text: String) = buildString {
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && text.startsWith("u", i + 1)) {
                append(text.substring(i + 2, i + 6).toInt(16).toChar())
                i += 6
            } else if (c == '\\' && i + 1 < text.length) {
                append(when (val n = text[i + 1]) { 'n' -> '\n'; 'r' -> '\r'; 't' -> '\t'; else -> n })
                i += 2
            } else { append(c); i++ }
        }
    }

    /** `> input` then one `operation = output` line each; read back as input to operation to output. */
    private fun render(results: Map<String, Map<String, String>>): String = buildString {
        for (result in results) {
            append("> ").append(escape(result.key)).append('\n')
            for (output in result.value) append(output.key).append(" = ").append(escape(output.value)).append('\n')
        }
    }

    private fun parse(text: String): Map<String, Map<String, String>> {
        val results = linkedMapOf<String, MutableMap<String, String>>()
        var current: MutableMap<String, String>? = null
        for (line in text.lines()) {
            when {
                line.startsWith("> ") -> current = linkedMapOf<String, String>().also { results[unescape(line.drop(2))] = it }
                line.isNotEmpty() -> {
                    val at = line.indexOf(" = ")
                    current!![line.substring(0, at)] = unescape(line.substring(at + 3))
                }
            }
        }
        return results
    }

    @Test
    fun `every conversion keeps its output`() {
        val actual = LinkedHashMap<String, Map<String, String>>()
        for (input in corpus) actual[input] = operations.mapValues { run(it.value, input) }

        if (System.getenv("XALI_GOLDEN") == "update") {
            file.writeText(render(actual))
            return
        }
        if (!file.exists()) fail("test/golden.txt is missing; write it with XALI_GOLDEN=update")
        val expected = parse(file.readText())

        val differences = ArrayList<String>()
        for (result in actual) {
            val input = result.key
            val pinned = expected[input]
            if (pinned == null) { differences += "no expected output for input ${escape(input)}"; continue }
            for (output in result.value) {
                if (pinned[output.key] != output.value) differences += "${escape(input)} | ${output.key}\n    expected ${pinned[output.key]?.let(::escape)}\n    actual   ${escape(output.value)}"
            }
        }
        for (input in expected.keys - actual.keys) differences += "input no longer in the corpus: ${escape(input)}"
        assertEquals(emptyList(), differences.take(20), "${differences.size} differences (showing 20); XALI_GOLDEN=update rewrites golden.txt")
    }

    @Test
    fun `the corpus and the operations are all in the file`() {
        if (System.getenv("XALI_GOLDEN") == "update" || !file.exists()) return
        val expected = parse(file.readText())
        assertEquals(corpus.toSet(), expected.keys)
        for (outputs in expected.values) assertEquals(operations.keys, outputs.keys)
    }
}
