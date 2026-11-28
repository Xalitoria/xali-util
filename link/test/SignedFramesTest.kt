import com.xalitoria.util.link.SignedFrames
import java.io.EOFException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a plugin's halves believe of each other: only a frame signed with their secret, made just now. */
class SignedFramesTest {
    private val frames = SignedFrames(maxFrame = 256)
    private val secret = "forwarding-secret"
    private val now = 1_700_000_000_000L
    private val body = "hello".toByteArray()

    @Test
    fun `a frame is opened with the secret it was signed with`() {
        val frame = frames.seal(secret, body, now)
        assertContentEquals(body, frames.open(secret, frame, now))
    }

    @Test
    fun `a secret is trimmed, as the file that holds it ends with a newline`() {
        val frame = frames.seal("$secret\n", body, now)
        assertContentEquals(body, frames.open(secret, frame, now))
    }

    @Test
    fun `another secret, a blank one or none opens nothing`() {
        val frame = frames.seal(secret, body, now)
        assertNull(frames.open("another", frame, now))
        assertNull(frames.open("  ", frame, now))
        assertNull(frames.open(null, frame, now))
    }

    @Test
    fun `nothing is sealed without a secret`() {
        assertFailsWith<IllegalArgumentException> { frames.seal("", body, now) }
    }

    @Test
    fun `a changed byte anywhere breaks the signature`() {
        val frame = frames.seal(secret, body, now)
        for (index in frame.indices) {
            val forged = frame.copyOf().also { it[index] = (it[index].toInt() xor 1).toByte() }
            assertNull(frames.open(secret, forged, now), "byte $index")
        }
    }

    @Test
    fun `a frame is in date for a minute either way and no longer`() {
        val frame = frames.seal(secret, body, now)
        assertContentEquals(body, frames.open(secret, frame, now + 60_000))
        assertContentEquals(body, frames.open(secret, frame, now - 60_000))
        assertNull(frames.open(secret, frame, now + 60_001))
        assertNull(frames.open(secret, frame, now - 60_001))
    }

    @Test
    fun `the skew is the frames' own setting`() {
        val strict = SignedFrames(maxSkewMillis = 1_000)
        val frame = strict.seal(secret, body, now)
        assertNull(strict.open(secret, frame, now + 1_001))
        assertContentEquals(body, strict.open(secret, frame, now + 1_000))
    }

    @Test
    fun `a truncated frame or one with nothing in it opens nothing`() {
        val frame = frames.seal(secret, body, now)
        assertNull(frames.open(secret, frame.copyOf(frame.size - 1), now))
        assertNull(frames.open(secret, frame.copyOf(10), now))
        assertNull(frames.open(secret, ByteArray(0), now))
    }

    @Test
    fun `a frame can be no bigger than the frames allow`() {
        assertFailsWith<IllegalArgumentException> { frames.seal(secret, ByteArray(300), now) }
        val biggest = frames.seal(secret, ByteArray(256 - 41), now)
        assertEquals(256, biggest.size)
        assertTrue(frames.isFrame(biggest))
        assertFalse(frames.isFrame(ByteArray(257)))
    }

    @Test
    fun `the proxy's check is about size alone`() {
        assertFalse(frames.isFrame(ByteArray(0)))
        assertFalse(frames.isFrame(ByteArray(41)))
        assertTrue(frames.isFrame(ByteArray(42)))
    }

    @Test
    fun `a body is written and read with a data stream`() {
        val frame = frames.sealWith(secret, now) { writeUTF("alice"); writeInt(7) }
        val read = frames.openWith(secret, frame, now) { readUTF() to readInt() }
        assertEquals("alice" to 7, read)
    }

    @Test
    fun `a body that ends too soon reads as nothing`() {
        val frame = frames.sealWith(secret, now) { writeUTF("alice") }
        assertNull(frames.openWith(secret, frame, now) { readUTF() to readInt() })
        assertFailsWith<EOFException> { java.io.DataInputStream(java.io.ByteArrayInputStream(ByteArray(0))).readInt() }
    }

    @Test
    fun `a reader that does not know the body gives nothing`() {
        val frame = frames.sealWith(secret, now) { writeByte(99) }
        assertNull(frames.openWith(secret, frame, now) { if (readUnsignedByte() == 1) "known" else null })
    }
}
