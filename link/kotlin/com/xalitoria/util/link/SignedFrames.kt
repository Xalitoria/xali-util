package com.xalitoria.util.link

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.security.MessageDigest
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
        val inner = ByteArrayOutputStream(HEADER + body.size).also { bytes ->
            DataOutputStream(bytes).apply {
                writeByte(VERSION)
                writeLong(now)
                write(body)
            }
        }.toByteArray()
        val frame = mac(secret, inner) + inner
        require(frame.size <= maxFrame) { "A message has at most $maxFrame bytes, and this one has ${frame.size}" }
        return frame
    }

    /** The body of [frame] if it is signed with [secret] and in date, otherwise null: unsigned, forged, another secret, truncated, too old or new, or another version. */
    fun open(secret: String?, frame: ByteArray, now: Long = System.currentTimeMillis()): ByteArray? {
        if (secret.isNullOrBlank() || !isFrame(frame)) return null
        val signature = frame.copyOfRange(0, MAC_BYTES)
        val inner = frame.copyOfRange(MAC_BYTES, frame.size)
        if (!MessageDigest.isEqual(signature, mac(secret, inner))) return null
        return try {
            DataInputStream(ByteArrayInputStream(inner)).run {
                if (readUnsignedByte() != VERSION) return null
                if (kotlin.math.abs(now - readLong()) > maxSkewMillis) return null
                readAllBytes()
            }
        } catch (e: IOException) {
            null
        }
    }

    /** A body written by [writer] to a data stream, signed as [seal] does. */
    fun sealWith(secret: String, now: Long = System.currentTimeMillis(), writer: DataOutputStream.() -> Unit): ByteArray =
        seal(secret, ByteArrayOutputStream().also { DataOutputStream(it).writer() }.toByteArray(), now)

    /** What [reader] makes of the body of [frame] with a data stream, or null when [open] gives none, [reader] gives none, or the body ends too soon. */
    fun <T : Any> openWith(secret: String?, frame: ByteArray, now: Long = System.currentTimeMillis(), reader: DataInputStream.() -> T?): T? {
        val body = open(secret, frame, now) ?: return null
        return try {
            DataInputStream(ByteArrayInputStream(body)).reader()
        } catch (e: IOException) {
            null
        }
    }

    private fun mac(secret: String, data: ByteArray): ByteArray = Mac.getInstance(ALGORITHM)
        .apply { init(SecretKeySpec(secret.trim().toByteArray(), ALGORITHM)) }
        .doFinal(data)

    companion object {
        const val DEFAULT_MAX_FRAME = 1024
        const val DEFAULT_MAX_SKEW_MILLIS = 60_000L

        /** Bumped when the envelope itself changes. The body's own format is the plugin's. */
        const val VERSION = 1

        private const val MAC_BYTES = 32
        private const val HEADER = 1 + 8
        private const val OVERHEAD = MAC_BYTES + HEADER
        private const val ALGORITHM = "HmacSHA256"
    }
}
