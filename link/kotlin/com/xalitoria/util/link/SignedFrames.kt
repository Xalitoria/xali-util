package com.xalitoria.util.link

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/**
 * The envelope of every message that a plugin's halves send each other over a plugin channel.
 *
 * A client can send on any plugin channel, so what reaches a plugin is only believed when it is signed with a secret that only the
 * halves have (Velocity's forwarding secret, see `ForwardingSecret` in util).
 *
 * Version 1 frame layout (`replayProtection = false`):
 * ```
 * [ HMAC-SHA256 of the rest: 32 bytes ][ version=1: 1 ][ timestamp millis: 8 ][ body ]
 * ```
 *
 * Version 2 frame layout (`replayProtection = true`):
 * ```
 * [ HMAC-SHA256: 32 bytes ][ version=2: 1 ][ timestamp millis: 8 ][ random nonce: 8 ][ body ]
 * ```
 * with HMAC bound to `(domain, context, header, body)` and single-use nonce/MAC tracking within [maxSkewMillis].
 *
 * The proxy never opens a frame: it has no use for what is in one, and [isFrame] is all it asks before it relays what a server sent.
 */
class SignedFrames @JvmOverloads constructor(
    /** The most a frame may be, signature and all. Bukkit refuses a plugin message of more than 32,766 bytes. */
    val maxFrame: Int = DEFAULT_MAX_FRAME,
    /** How far from now the time of a frame may be, in either direction, for the frame to be believed. */
    val maxSkewMillis: Long = DEFAULT_MAX_SKEW_MILLIS,
    /** Optional domain separation tag (typically the plugin channel name) bound into every HMAC. */
    val domain: String = "",
    /** Enables v2 frames with 8-byte random nonces and bounded single-use replay rejection within [maxSkewMillis]. */
    val replayProtection: Boolean = false,
) {
    private val headerSize = if (replayProtection) HEADER_V2 else HEADER
    private val overhead = MAC_BYTES + headerSize
    private val expectedVersion = if (replayProtection) VERSION_REPLAY else VERSION
    private val domainBytes: ByteArray = if (domain.isEmpty()) EMPTY_BYTES else domain.toByteArray(Charsets.UTF_8)
    private val nonceRandom = if (replayProtection) SecureRandom() else null
    private val seenFrames = if (replayProtection) LinkedHashMap<ReplayKey, Long>(256, 0.75f, false) else null
    private val seenLock = if (replayProtection) Any() else null
    private var insertsSinceSweep = 0

    init {
        require(maxFrame > overhead) { "maxFrame must leave room for the signature and the header: more than $overhead" }
        require(maxSkewMillis > 0) { "maxSkewMillis must be positive" }
    }

    /** Whether [frame] has a plausible size for a sealed message: all the proxy checks before it relays one. */
    fun isFrame(frame: ByteArray): Boolean = frame.size in (overhead + 1)..maxFrame

    /** [body] signed with [secret], made at [now] (milliseconds since the epoch). Throws when there is no secret or it is too big. */
    @JvmOverloads
    fun seal(secret: String, body: ByteArray, now: Long = System.currentTimeMillis(), context: String = ""): ByteArray {
        require(secret.isNotBlank()) { "There is no secret to sign with" }
        require(body.isNotEmpty()) { "A message body must not be empty" }
        val total = overhead + body.size
        require(total <= maxFrame) { "A message has at most $maxFrame bytes, and this one has $total" }
        val frame = ByteArray(total)
        writeHeader(frame, now)
        System.arraycopy(body, 0, frame, overhead, body.size)
        signInto(secret, frame, total, context)
        return frame
    }

    /** The body of [frame] if it is signed with [secret] and in date, otherwise null: unsigned, forged, another secret, truncated, too old or new, replayed, or another version. */
    @JvmOverloads
    fun open(secret: String?, frame: ByteArray, now: Long = System.currentTimeMillis(), context: String = ""): ByteArray? =
        if (verify(secret, frame, now, context)) frame.copyOfRange(overhead, frame.size) else null

    /** A body written by [writer] to a data stream, signed as [seal] does. */
    @JvmOverloads
    fun sealWith(
        secret: String,
        now: Long = System.currentTimeMillis(),
        context: String = "",
        writer: DataOutputStream.() -> Unit,
    ): ByteArray {
        require(secret.isNotBlank()) { "There is no secret to sign with" }
        val buffer = FrameBuffer(minOf(256, maxFrame), overhead)
        DataOutputStream(buffer).writer()
        val total = buffer.size()
        require(total > overhead) { "A message body must not be empty" }
        require(total <= maxFrame) { "A message has at most $maxFrame bytes, and this one has $total" }
        val frame = buffer.toExactArray()
        writeHeader(frame, now)
        signInto(secret, frame, total, context)
        return frame
    }

    /** What [reader] makes of the body of [frame] with a data stream, or null when [open] gives none, [reader] gives none, or the body ends too soon. */
    @JvmOverloads
    fun <T : Any> openWith(
        secret: String?,
        frame: ByteArray,
        now: Long = System.currentTimeMillis(),
        context: String = "",
        reader: DataInputStream.() -> T?,
    ): T? {
        if (!verify(secret, frame, now, context)) return null
        return try {
            DataInputStream(ByteArrayInputStream(frame, overhead, frame.size - overhead)).reader()
        } catch (_: IOException) {
            null
        }
    }

    private fun writeHeader(frame: ByteArray, now: Long) {
        frame[MAC_BYTES] = expectedVersion.toByte()
        val offset = MAC_BYTES + 1
        frame[offset] = (now ushr 56).toByte()
        frame[offset + 1] = (now ushr 48).toByte()
        frame[offset + 2] = (now ushr 40).toByte()
        frame[offset + 3] = (now ushr 32).toByte()
        frame[offset + 4] = (now ushr 24).toByte()
        frame[offset + 5] = (now ushr 16).toByte()
        frame[offset + 6] = (now ushr 8).toByte()
        frame[offset + 7] = now.toByte()
        val rng = nonceRandom ?: return
        val nonce = ByteArray(NONCE_BYTES)
        rng.nextBytes(nonce)
        System.arraycopy(nonce, 0, frame, MAC_BYTES + 1 + 8, NONCE_BYTES)
    }

    private fun verify(secret: String?, frame: ByteArray, now: Long, context: String): Boolean {
        if (secret.isNullOrBlank() || !isFrame(frame)) return false
        val state = macFor(secret)
        updateScope(state.mac, domainBytes, context)
        state.mac.update(frame, MAC_BYTES, frame.size - MAC_BYTES)
        state.mac.doFinal(state.digest, 0)
        var diff = 0
        for (i in 0 until MAC_BYTES) diff = diff or (frame[i].toInt() xor state.digest[i].toInt())
        if (diff != 0 || (frame[MAC_BYTES].toInt() and 0xFF) != expectedVersion) return false
        val offset = MAC_BYTES + 1
        val timestamp = ((frame[offset].toLong() and 0xFFL) shl 56) or
            ((frame[offset + 1].toLong() and 0xFFL) shl 48) or
            ((frame[offset + 2].toLong() and 0xFFL) shl 40) or
            ((frame[offset + 3].toLong() and 0xFFL) shl 32) or
            ((frame[offset + 4].toLong() and 0xFFL) shl 24) or
            ((frame[offset + 5].toLong() and 0xFFL) shl 16) or
            ((frame[offset + 6].toLong() and 0xFFL) shl 8) or
            (frame[offset + 7].toLong() and 0xFFL)
        val skew = now - timestamp
        if (skew == Long.MIN_VALUE || abs(skew) > maxSkewMillis) return false
        return recordReplay(frame, timestamp, now)
    }

    private fun recordReplay(frame: ByteArray, timestamp: Long, now: Long): Boolean {
        val seen = seenFrames ?: return true
        val lock = seenLock ?: return true
        val key = ReplayKey(frame.copyOfRange(0, MAC_BYTES))
        val expiresAt = if (Long.MAX_VALUE - maxSkewMillis >= timestamp) timestamp + maxSkewMillis else Long.MAX_VALUE
        synchronized(lock) {
            if (seen.containsKey(key)) return false
            insertsSinceSweep++
            if (seen.size >= MAX_SEEN || (seen.size > 256 && insertsSinceSweep >= 256)) {
                insertsSinceSweep = 0
                val iter = seen.entries.iterator()
                while (iter.hasNext()) {
                    if (iter.next().value < now) iter.remove()
                }
            }
            if (seen.size >= MAX_SEEN) {
                val iter = seen.entries.iterator()
                if (iter.hasNext()) {
                    iter.next()
                    iter.remove()
                }
            }
            seen[key] = expiresAt
        }
        return true
    }

    private fun signInto(secret: String, frame: ByteArray, length: Int, context: String) {
        val state = macFor(secret)
        updateScope(state.mac, domainBytes, context)
        state.mac.update(frame, MAC_BYTES, length - MAC_BYTES)
        state.mac.doFinal(frame, 0)
    }

    private class ReplayKey(private val mac: ByteArray) {
        private val hash: Int = mac.contentHashCode()
        override fun equals(other: Any?): Boolean = other is ReplayKey && mac.contentEquals(other.mac)
        override fun hashCode(): Int = hash
    }

    private class FrameBuffer(initialCapacity: Int, overhead: Int) : ByteArrayOutputStream(maxOf(initialCapacity, overhead + 16)) {
        init {
            count = overhead
        }

        fun toExactArray(): ByteArray = if (buf.size == count) buf else buf.copyOf(count)
    }

    private class MacState {
        val mac: Mac = Mac.getInstance(ALGORITHM)
        val sha256: MessageDigest = MessageDigest.getInstance("SHA-256")
        val digest = ByteArray(MAC_BYTES)
        val intBuf = ByteArray(4)
        var lastSecretHash: ByteArray? = null
    }

    companion object {
        const val DEFAULT_MAX_FRAME = 1024
        const val DEFAULT_MAX_SKEW_MILLIS = 60_000L

        /** Bumped when the envelope itself changes. The body's own format is the plugin's. */
        const val VERSION = 1

        /** Envelope version used when [replayProtection] is enabled (`[MAC:32][version=2:1][timestamp:8][nonce:8][body]`). */
        const val VERSION_REPLAY = 2

        const val NONCE_BYTES = 8
        private const val MAC_BYTES = 32
        private const val HEADER = 1 + 8
        private const val HEADER_V2 = 1 + 8 + NONCE_BYTES
        const val OVERHEAD = MAC_BYTES + HEADER
        const val OVERHEAD_V2 = MAC_BYTES + HEADER_V2
        private const val MAX_SEEN = 16_384
        private const val ALGORITHM = "HmacSHA256"
        private val EMPTY_BYTES = ByteArray(0)

        private val macState = ThreadLocal.withInitial { MacState() }

        private fun macFor(secret: String): MacState {
            val state = macState.get()
            val bytes = secret.trim().toByteArray(Charsets.UTF_8)
            val hash = state.sha256.digest(bytes)
            if (state.lastSecretHash?.contentEquals(hash) != true) {
                state.mac.init(SecretKeySpec(bytes, ALGORITHM))
                state.lastSecretHash = hash
            }
            return state
        }

        private fun updateScope(mac: Mac, domainBytes: ByteArray, context: String) {
            if (domainBytes.isEmpty() && context.isEmpty()) return
            val contextBytes = if (context.isEmpty()) EMPTY_BYTES else context.toByteArray(Charsets.UTF_8)
            updateInt(mac, domainBytes.size)
            if (domainBytes.isNotEmpty()) mac.update(domainBytes)
            updateInt(mac, contextBytes.size)
            if (contextBytes.isNotEmpty()) mac.update(contextBytes)
        }

        private fun updateInt(mac: Mac, value: Int) {
            val buf = macState.get().intBuf
            buf[0] = (value ushr 24).toByte()
            buf[1] = (value ushr 16).toByte()
            buf[2] = (value ushr 8).toByte()
            buf[3] = value.toByte()
            mac.update(buf, 0, 4)
        }
    }
}
