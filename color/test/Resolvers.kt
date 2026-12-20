import com.xalitoria.util.color.Color
import com.xalitoria.util.color.applyColors
import com.xalitoria.util.color.applyHexCodes
import com.xalitoria.util.color.componentColors
import com.xalitoria.util.color.gradient
import com.xalitoria.util.color.resolver.AllColorResolver
import com.xalitoria.util.color.resolver.BukkitCodeResolver
import com.xalitoria.util.color.resolver.BukkitDecorResolver
import com.xalitoria.util.color.resolver.ColorResolver
import com.xalitoria.util.color.resolver.HexColorResolver
import com.xalitoria.util.color.resolver.MojangCodeResolver
import com.xalitoria.util.color.resolver.TemplateGradientResolver
import com.xalitoria.util.color.stripColors
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** The functions are one-liners that call the resolvers; this is what the resolvers do that the functions don't show. */
class Resolvers {
    private val text = "&lbold &cred &#00ff88green &x&0&0&f&f&0&0bukkit {#gold}named §ctail"

    @Test
    fun `the functions are the resolvers`() {
        assertEquals(text.applyColors(), AllColorResolver.legacy(text))
        assertEquals(text.componentColors(), AllColorResolver.component(text))
        assertEquals(text.stripColors(), AllColorResolver.strip(text))
        assertEquals("&#ff0000x".applyHexCodes(), HexColorResolver.legacy("&#ff0000x"))
    }

    @Test
    fun `a resolver takes strings, lists and arrays`() {
        val list = ["&ca", "&lb"]
        assertEquals(["§ca", "§lb"], BukkitDecorResolver.legacy(BukkitCodeResolver.legacy(list)))
        assertContentEquals(arrayOf("a", "b"), AllColorResolver.strip(arrayOf("&ca", "&lb")))
        assertEquals(list.map(AllColorResolver::component), AllColorResolver.component(list))
    }

    @Test
    fun `mojang codes become tags and the rest is left for the codes that read an ampersand`() {
        val clear = "<!obf><!b><!st><!u><!i>"
        assertEquals("$clear<color:#ff0000>a", MojangCodeResolver.component("§x§f§f§0§0§0§0a"))
        assertEquals("&ca&l", MojangCodeResolver.component("§ca§l"))
        assertEquals("a", MojangCodeResolver.strip("§ca"))
        assertEquals("§ca", MojangCodeResolver.legacy("§ca"))
        // Unknown §<char> markers (e.g. AdvancedEnchantments' §z) and trailing § are consumed cleanly.
        assertEquals("&c* &7Heals", MojangCodeResolver.component("§z§c* §7Heals§"))
        assertEquals("* Heals", MojangCodeResolver.strip("§z§c* §7Heals§"))
        assertEquals("z", AllColorResolver.component("§zz"))
        assertEquals("z", AllColorResolver.strip("§zz"))
    }

    @Test
    fun `a resolver that does not know a mode leaves the text alone`() {
        val bare = object : ColorResolver() {}
        assertEquals(text, bare.legacy(text))
        assertEquals(text, bare.component(text))
        assertEquals(text, bare.strip(text))
    }

    @Test
    fun `single-character decorated gradient has no NaN and unpaired markers strip cleanly`() {
        val grad = "&lA".gradient(Color["ff0000"]!!, Color["0000ff"]!!)
        assertEquals(-1, grad.indexOf("NaN"), grad)
        assertEquals("hi", TemplateGradientResolver.strip("{#red<}hi"))
        assertEquals("hi", TemplateGradientResolver.strip("{#blue>}hi"))
        assertEquals("hi", TemplateGradientResolver.strip("{#gold<>}hi"))
    }
}
