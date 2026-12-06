package com.xalitoria.util.redis

import redis.clients.jedis.RedisClient
import redis.clients.jedis.exceptions.JedisNoScriptException
import java.security.MessageDigest

/** A value [key] holds, as of [modified] (milliseconds by Redis's clock). A null [value] is a removal, which is kept so that an old copy elsewhere cannot bring the key back. */
class Versioned(val key: String, val modified: Long, val value: String?)

/** What [VersionedHash.assign] did. */
sealed interface Assigned {
    /** The save was taken and is [modified] by Redis's clock. */
    class Taken(val modified: Long) : Assigned

    /** Redis already holds a newer [held] copy (null when it is no longer there to read), so the save was turned down. */
    class Newer(val held: Versioned?) : Assigned
}

/**
 * A set of values kept in one Redis hash, in which the newest save of a key wins, and a channel that is told the key
 * whenever one is taken. Everything several plugins or servers agree on without anybody being online for it can use
 * this: the hash holds the set, the channel says what changed.
 *
 * A hash field is `<modified>|<value>`, nothing after the bar for a removal. Redis itself says what time a save was: a
 * sender gives only how long ago it saved (a length of time on its own clock, so nobody's clock being wrong matters)
 * and Redis counts back from its own. The decision is made inside Redis, in a script, so two saves at once can't both
 * win. A value is any text but the empty one, which is what a removal looks like; it may hold bars.
 */
class VersionedHash(
    /** The hash's name in Redis. */
    val hash: String,
    /** The channel told the key whenever a save is taken. */
    val channel: String,
) {
    private val keys: List<String> = [hash, channel]

    /**
     * Saves [value] (null removes [key]), which happened [age] milliseconds ago by the sender's clock. It is taken when
     * that is newer than the copy held (a removal also when just as new).
     */
    fun assign(client: RedisClient, key: String, age: Long, value: String?): Assigned =
        when (val result = evalCached(client, ASSIGN, ASSIGN_SHA, listOf(key, age.coerceAtLeast(0L).toString(), field(value)))) {
            is Long -> Assigned.Taken(result)
            else -> Assigned.Newer(text(result)?.let { decode(key, it) })
        }

    /**
     * Offers [entry] with the time it already has, which is taken when that is newer than the copy held, a removal
     * too: unlike [assign] this is the offer of something already known, so a removal just as old as a copy held
     * doesn't replace it. True when it was taken.
     */
    fun restore(client: RedisClient, entry: Versioned): Boolean =
        evalCached(client, RESTORE, RESTORE_SHA, listOf(entry.key, entry.modified.toString(), field(entry.value))) == 1L

    private fun evalCached(client: RedisClient, script: String, sha: String, args: List<String>): Any? = try {
        client.evalsha(sha, keys, args)
    } catch (_: JedisNoScriptException) {
        client.eval(script, keys, args)
    }

    /** Everything the hash holds, removals included. A field that is not in the form of [encode] is left out. */
    fun readAll(client: RedisClient): List<Versioned> = client.hgetAll(hash).mapNotNull { (key, value) -> decode(key, value) }

    /** What the hash holds for [key]; null when nothing, or nothing that can be read. */
    fun read(client: RedisClient, key: String): Versioned? = client.hget(hash, key)?.let { decode(key, it) }

    private fun text(reply: Any?): String? = when (reply) {
        is String -> reply
        is ByteArray -> String(reply)
        else -> null
    }

    companion object {
        /**
         * Takes a save that happened ARGV[2] milliseconds ago by the sender's clock, counted back from Redis's own,
         * if that is newer than the copy held (a removal also if just as new), and tells the channel. Returns the
         * time it was given, or the copy held when that is newer.
         */
        private const val ASSIGN = """
            if redis.replicate_commands then redis.replicate_commands() end
            local time = redis.call('TIME')
            local modified = tonumber(time[1]) * 1000 + math.floor(tonumber(time[2]) / 1000) - tonumber(ARGV[2])
            local current = redis.call('HGET', KEYS[1], ARGV[1])
            local held = 0
            if current then held = tonumber(string.match(current, '^(%d+)|')) or 0 end
            if ARGV[3] == '' then
                if modified < held then return current end
                if current and modified == held and current == (held .. '|') then return current end
            elseif modified <= held then
                return current
            end
            redis.call('HSET', KEYS[1], ARGV[1], modified .. '|' .. ARGV[3])
            redis.call('PUBLISH', KEYS[2], ARGV[1])
            return modified
        """

        /** Takes an entry with the time it already has, if that is newer than the copy held, and tells the channel. Returns 1 when it was taken. */
        private const val RESTORE = """
            local current = redis.call('HGET', KEYS[1], ARGV[1])
            local held = 0
            if current then held = tonumber(string.match(current, '^(%d+)|')) or 0 end
            local modified = tonumber(ARGV[2])
            if current and modified <= held then return 0 end
            redis.call('HSET', KEYS[1], ARGV[1], ARGV[2] .. '|' .. ARGV[3])
            redis.call('PUBLISH', KEYS[2], ARGV[1])
            return 1
        """

        private val ASSIGN_SHA = sha1(ASSIGN)
        private val RESTORE_SHA = sha1(RESTORE)

        private fun sha1(script: String): String {
            val digest = MessageDigest.getInstance("SHA-1").digest(script.toByteArray(Charsets.UTF_8))
            val hex = "0123456789abcdef"
            val chars = CharArray(digest.size * 2)
            for (i in digest.indices) {
                val b = digest[i].toInt() and 0xFF
                chars[i * 2] = hex[b ushr 4]
                chars[i * 2 + 1] = hex[b and 0xF]
            }
            return String(chars)
        }

        /** The form of a hash field: `<modified>|<value>`, with nothing after the bar for a removal. */
        fun encode(entry: Versioned): String = "${entry.modified}|${field(entry.value)}"

        private fun field(value: String?): String {
            require(value == null || value.isNotEmpty()) { "A value can't be empty, which is how a removal is kept; null removes" }
            return value.orEmpty()
        }

        /** The entry [key] holds as [field]; null for a field that isn't in that form. */
        fun decode(key: String, field: String): Versioned? {
            val bar = field.indexOf('|')
            val modified = field.substring(0, bar.coerceAtLeast(0)).toLongOrNull() ?: return null
            return Versioned(key, modified, field.substring(bar + 1).ifEmpty { null })
        }
    }
}
