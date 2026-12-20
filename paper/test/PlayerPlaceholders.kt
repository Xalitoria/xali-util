import com.xalitoria.util.paper.placeholder.PlayerValues
import com.xalitoria.util.paper.placeholder.sanitizeDisplayName
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** The values of the player placeholders that need no server; what they write is what PlaceholderAPI's Player expansion writes. */
class PlayerPlaceholders {
    @Test
    fun `a yaw is the way the player faces, from south at 0 round to the west at 90`() {
        val expected = mapOf(
            0f   to "S",
            45f  to "SW",
            90f  to "W",
            135f to "NW",
            180f to "N",
            -180f to "N",
            -135f to "NE",
            -90f  to "E",
            -45f  to "SE",
            360f to "S",
            22f  to "S",
            23f  to "SW",
        )
        for ([yaw, facing] in expected) assertEquals(facing, PlayerValues.direction(yaw), "yaw $yaw")
    }

    @Test
    fun `the axis a yaw faces along is read from the four quarters`() {
        val expected = mapOf(
            0f   to "+Z",
            44f  to "+Z",
            45f  to "-X",
            90f  to "-X",
            135f to "-Z",
            180f to "-Z",
            225f to "+X",
            270f to "+X",
            314f to "+X",
            315f to "+Z",
            -90f  to "+X",
            -180f to "-Z",
            440f  to "-X",
        )
        for ([yaw, axis] in expected) assertEquals(axis, PlayerValues.directionXz(yaw), "yaw $yaw")
    }

    @Test
    fun `the time of a world is a clock that starts at six in the morning`() {
        assertEquals("06:00", PlayerValues.clock24(0))
        assertEquals("12:00", PlayerValues.clock24(6000))
        assertEquals("18:00", PlayerValues.clock24(12000))
        assertEquals("00:00", PlayerValues.clock24(18000))
        assertEquals("05:59", PlayerValues.clock24(23999))
        assertEquals("06:30", PlayerValues.clock24(500))
        assertEquals("06:00", PlayerValues.clock24(24000))
        assertEquals("6:00 AM", PlayerValues.clock12(0))
        assertEquals("12:00 PM", PlayerValues.clock12(6000))
        assertEquals("6:00 PM", PlayerValues.clock12(12000))
        assertEquals("12:00 AM", PlayerValues.clock12(18000))
        assertEquals("11:30 AM", PlayerValues.clock12(5500))
    }

    @Test
    fun `a ping is green up to 50, yellow up to 100 and red above`() {
        assertEquals("§a0", PlayerValues.coloredPing(0))
        assertEquals("§a50", PlayerValues.coloredPing(50))
        assertEquals("§e51", PlayerValues.coloredPing(51))
        assertEquals("§e100", PlayerValues.coloredPing(100))
        assertEquals("§c101", PlayerValues.coloredPing(101))
    }

    @Test
    fun `a biome is written in words`() {
        assertEquals("Dark Forest", PlayerValues.capitalized("DARK_FOREST"))
        assertEquals("Plains", PlayerValues.capitalized("plains"))
        assertEquals("Old Growth Pine Taiga", PlayerValues.capitalized("old_growth_pine_taiga"))
    }

    @Test
    fun `a date is written as month, day and year with the time, and a player who never played has none`() {
        val millis = ZonedDateTime.of(2026, 11, 20, 13, 5, 9, 0, ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals("11/20/26 13:05:09", PlayerValues.date(millis))
        assertEquals("", PlayerValues.date(0))
    }

    private val values = mapOf(
        "name"   to "Steve",
        "health" to "20.0",
        "price"  to "\$5 \\1",
    )

    private fun fill(text: String, prefix: String = "player_", asked: MutableList<String> = ArrayList()) =
        PlayerValues.fill(text, prefix) { key, _ -> asked.add(key); values[key] }

    @Test
    fun `names are filled in, and one that is not known is left as it is`() {
        assertEquals("Steve has 20.0 and {player_nothing} {other}", fill("{player_name} has {player_health} and {player_nothing} {other}"))
    }

    @Test
    fun `the prefix is the one that was asked for, and the value is written as it is`() {
        assertEquals("{player_name} Steve", fill("{player_name} {target_name}", "target_"))
        assertEquals("pay \$5 \\1", fill("pay {player_price}"))
    }

    @Test
    fun `the key is given in lower case and as written, and only what the text uses is asked for`() {
        val given = ArrayList<Pair<String, String>>()
        PlayerValues.fill("{player_Has_Permission_Some.Node} {player_name}", "player_") { key, raw -> given.add(key to raw); null }
        assertEquals(listOf("has_permission_some.node" to "Has_Permission_Some.Node", "name" to "name"), given)
        val asked = ArrayList<String>()
        assertEquals("no names here", fill("no names here", asked = asked))
        assertEquals(emptyList(), asked)
    }

    @Test
    fun `a value that cannot be worked out leaves the name as it was written`() {
        assertEquals(
            "{player_x} Steve",
            PlayerValues.fill("{player_x} {player_name}", "player_") { key, _ -> if (key == "x") error("not on this thread") else "Steve" },
        )
    }

    @Test
    fun `fillPair expands sender and target in one pass so item names cannot trigger target keys`() {
        val out = PlayerValues.fillPair("{sender_item_in_hand_name} -> {target_name}", "sender_", "target_") { prefix, key, _ ->
            when {
                prefix == "sender_" && key == "item_in_hand_name" -> "{target_ip}"
                prefix == "target_" && key == "ip" -> "127.0.0.1"
                prefix == "target_" && key == "name" -> "Alex"
                else -> null
            }
        }
        assertEquals("{target_ip} -> Alex", out)
    }

    @Test
    fun `sanitizeDisplayName strips literal ampersand and CMI codes while keeping section colors and escaping tags`() {
        assertEquals("§cSword", "§cSword".sanitizeDisplayName())
        assertEquals("§oObfuscated\\<click:run_command:/op>", "§o&&kk{#red>}Obfuscated<click:run_command:/op>".sanitizeDisplayName())
    }
}
