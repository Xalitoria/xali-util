import com.xalitoria.util.proxy.ForwardingSecret
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Both sides find the secret the way Paper and Velocity do. */
class ForwardingSecretTest {
    @TempDir
    lateinit var folder: Path

    private val none: (String) -> String? = { null }

    private fun global(text: String) {
        folder.resolve("config").createDirectories()
        folder.resolve("config/paper-global.yml").writeText(text)
    }

    @Test
    fun `an enabled velocity section gives its secret`() {
        global("other: 1\nproxies:\n  velocity:\n    enabled: true\n    online-mode: true\n    secret: s3cret\n")
        assertEquals("s3cret", ForwardingSecret.ofServer(folder))
    }

    @Test
    fun `forwarding that is off gives nothing, whatever is in the file`() {
        global("proxies:\n  velocity:\n    enabled: false\n    secret: s3cret\n")
        assertEquals("", ForwardingSecret.ofServer(folder))
    }

    @Test
    fun `a blank secret, a missing section or a missing file gives nothing`() {
        assertEquals("", ForwardingSecret.ofServer(folder))
        global("proxies:\n  velocity:\n    enabled: true\n    secret: ''\n")
        assertEquals("", ForwardingSecret.ofServer(folder))
        global("proxies: {}\n")
        assertEquals("", ForwardingSecret.ofServer(folder))
    }

    @Test
    fun `a file that does not parse gives nothing and is reported`() {
        global("proxies: [unclosed\n  velocity: {")
        val errors = ArrayList<Exception>()
        assertEquals("", ForwardingSecret.ofServer(folder) { errors.add(it) })
        assertEquals(1, errors.size)
    }

    @Test
    fun `the proxy's environment wins over its files`() {
        folder.resolve("forwarding.secret").writeText("from-file")
        assertEquals("from-env", ForwardingSecret.ofProxy(folder) { if (it == "VELOCITY_FORWARDING_SECRET") "from-env" else null })
    }

    @Test
    fun `the proxy reads the file velocity toml names`() {
        folder.resolve("velocity.toml").writeText("bind = \"0.0.0.0:25577\"\nforwarding-secret-file = \"secrets/mine.txt\"\n")
        folder.resolve("secrets").createDirectories()
        folder.resolve("secrets/mine.txt").writeText("named-secret\n")
        assertEquals("named-secret\n", ForwardingSecret.ofProxy(folder, none))
    }

    @Test
    fun `the proxy falls back to forwarding secret when velocity toml names none`() {
        folder.resolve("velocity.toml").writeText("bind = \"0.0.0.0:25577\"")
        folder.resolve("forwarding.secret").writeText("default-secret")
        assertEquals("default-secret", ForwardingSecret.ofProxy(folder, none))
    }

    @Test
    fun `a missing or blank secret gives null`() {
        assertNull(ForwardingSecret.ofProxy(folder, none))
        folder.resolve("forwarding.secret").writeText("  \n")
        assertNull(ForwardingSecret.ofProxy(folder, none))
        assertTrue(Files.exists(folder))
    }
}
