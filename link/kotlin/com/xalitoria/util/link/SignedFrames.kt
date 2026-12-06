package com.xalitoria.util.link

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * The envelope of every message that a plugin's halves send each other over a plugin channel.
 *
 * A client can send on any plugin channel, so what reaches a plugin is only believed when it is signed with a secret that only the
 * halves have (Velocity's forwarding secret, see `ForwardingSecret` in util). A frame is
 *
 * ```
 * [ HMAC-SHA256 of the rest: 32 bytes ][ version: 1 ][ time it was made, milliseconds since the epoch: 8 ][ body ]
 * ```
 *
 * [open] gives the body only for a frame that is signed with the same secret, is of this [VERSION], was made no more than
 * [maxSkewMillis] from now (so a frame that was kept cannot be played again later), and is at most [maxFrame] bytes. What the
 * body holds is up to the plugin: write it with [seal] or [sealWith] and read it with [open] or [openWith], and keep opcodes append-only.
 *
 * The proxy never opens a frame: it has no use for what is in one, and [isFrame] is all it asks before it relays what a server sent.
 */
class SignedFrames(
    /** The most a frame may be, signature and all. Bukkit refuses a plugin message of more than 32,766 bytes. */
    val maxFrame: Int = DEFAULT_MAX_FRAME,
    /** How far from now the time of a frame may be, in either direction, for the frame to be believed. */
    val maxSkewMillis: Long = DEFAULT_MAX_SKEW_MILLIS,
) {
    init {
        require(maxFrame > OVERHEAD) { "maxFrame must leave room for the signature and the header: more than $OVERHEAD" }
        require(maxSkewMillis > 0) { "maxSkewMillis must be positive" }
    }

    /** Whether [frame] has a plausible size for a sealed message: all the proxy checks before it relays one. */
    fun isFrame(frame: ByteArray): Boolean = frame.size in (OVERHEAD + 1)..maxFrame

    /** [body] signed with [secret], made at [now] (milliseconds since the epoch). Throws when there is no secret or it is too big. */
    fun seal(secret: String, body: ByteArray, now: Long = System.currentTimeMillis()): ByteArray {
        require(secret.isNotBlank()) { "There is no secret to sign with" }
        require(body.isNotEmpty()) { "A message body must not be empty" }
        val total = OVERHEAD + body.size
        require(total <= maxFrame) { "A message has at most $maxFrame bytes, and this one has $total" }
        val frame = ByteArray(total)
        writeHeader(frame, now)
        System.arraycopy(body, 0, frame, OVERHEAD, body.size)
        signInto(secret, frame, total)
        return frame
    }

    /** The body of [frame] if it is signed with [secret] and in date, otherwise null: unsigned, forged, another secret, truncated, too old or new, or another version. */
    fun open(secret: String?, frame: ByteArray, now: Long = System.currentTimeMillis()): ByteArray? {
        if (!verify(secret, frame, now)) return null
        return frame.copyOfRange(OVERHEAD, frame.size)
    }

    /** A body written by [writer] to a data stream, signed as [seal] does. */
    fun sealWith(secret: String, now: Long = System.currentTimeMillis(), writer: DataOutputStream.() -> Unit): ByteArray {
        require(secret.isNotBlank()) { "There is no secret to sign with" }
        val buffer = FrameBuffer(minOf(256, maxFrame))
        DataOutputStream(buffer).writer()
        val total = buffer.size()
        require(total > OVERHEAD) { "A message body must not be empty" }
        require(total <= maxFrame) { "A message has at most $maxFrame bytes, and this one has $total" }
        val frame = buffer.toExactArray()
        writeHeader(frame, now)
        signInto(secret, frame, total)
        return frame
    }

    /** What [reader] makes of the body of [frame] with a data stream, or null when [open] gives none, [reader] gives none, or the body ends too soon. */
    fun <T : Any> openWith(secret: String?, frame: ByteArray, now: Long = System.currentTimeMillis(), reader: DataInputStream.() -> T?): T? {
        if (!verify(secret, frame, now)) return null
        return try {
            DataInputStream(ByteArrayInputStream(frame, OVERHEAD, frame.size - OVERHEAD)).reader()
        } catch (e: IOException) {
            null
        }
    }

    private fun verify(secret: String?, frame: ByteArray, now: Long): Boolean {
        if (secret.isNullOrBlank() || !isFrame(frame)) return false
        val state = macFor(secret)
        state.mac.update(frame, MAC_BYTES, frame.size - MAC_BYTES)
        state.mac.doFinal(state.digest, 0)
        var diff = 0
        for (i in 0 until MAC_BYTES) {
            diff = diff or (frame[i].toInt() xor state.digest[i].toInt())
        }
        if (diff != 0) return false
        if ((frame[MAC_BYTES].toInt() and 0xFF) != VERSION) return false
        val timestamp = readLong(frame, MAC_BYTES + 1)
        val skew = now - timestamp
        return skew != Long.MIN_VALUE && kotlin.math.abs(skew) <= maxSkewMillis
    }

    private fun signInto(secret: String, frame: ByteArray, length: Int) {
        val state = macFor(secret)
        state.mac.update(frame, MAC_BYTES, length - MAC_BYTES)
        state.mac.doFinal(frame, 0)
    }

    private class FrameBuffer(initialCapacity: Int) : ByteArrayOutputStream(maxOf(initialCapacity, OVERHEAD + 16)) {
        init {
            count = OVERHEAD
        }

        fun toExactArray(): ByteArray = if (buf.size == count) buf else buf.copyOf(count)
    }

    private class MacState {
        val mac: Mac = Mac.getInstance(ALGORITHM)
        val digest = ByteArray(MAC_BYTES)
        var lastSecret: String? = null
    }

    companion object {
        const val DEFAULT_MAX_FRAME = 1024
        const val DEFAULT_MAX_SKEW_MILLIS = 60_000L

        /** Bumped when the envelope itself changes. The body's own format is the plugin's. */
        const val VERSION = 1

        private const val MAC_BYTES = 32
        private const val HEADER = 1 + 8
        private const val OVERHEAD = MAC_BYTES + HEADER
        private const val ALGORITHM = "HmacSHA256"

        private val macState = ThreadLocal.withInitial { MacState() }

        private fun macFor(secret: String): MacState {
            val state = macState.get()
            if (state.lastSecret != secret) {
                state.mac.init(SecretKeySpec(secret.trim().toByteArray(Charsets.UTF_8), ALGORITHM))
                state.lastSecret = secret
            }
            return state
        }

        private fun writeHeader(frame: ByteArray, now: Long) {
            frame[MAC_BYTES] = VERSION.toByte()
            frame[MAC_BYTES + 1] = (now ushr 56).toByte()
            frame[MAC_BYTES + 2] = (now ushr 48).toByte()
            frame[MAC_BYTES + 3] = (now ushr 40).toByte()
            frame[MAC_BYTES + 4] = (now ushr 32).toByte()
            frame[MAC_BYTES + 5] = (now ushr 24).toByte()
            frame[MAC_BYTES + 6] = (now ushr 16).toByte()
            frame[MAC_BYTES + 7] = (now ushr 8).toByte()
            frame[MAC_BYTES + 8] = now.toByte()
        }

        private fun readLong(frame: ByteArray, offset: Int): Long =
            ((frame[offset].toLong() and 0xFFL) shl 56) or
                ((frame[offset + 1].toLong() and 0xFFL) shl 48) or
                ((frame[offset + 2].toLong() and 0xFFL) shl 40) or
                ((frame[offset + 3].toLong() and 0xFFL) shl 32) or
                ((frame[offset + 4].toLong() and 0xFFL) shl 24) or
                ((frame[offset + 5].toLong() and 0xFFL) shl 16) or
                ((frame[offset + 6].toLong() and 0xFFL) shl 8) or
                (frame[offset + 7].toLong() and 0xFFL)
    }
}
