package com.xalitoria.util.redis

import redis.clients.jedis.DefaultJedisClientConfig
import redis.clients.jedis.HostAndPort
import redis.clients.jedis.Jedis
import redis.clients.jedis.JedisPubSub
import redis.clients.jedis.RedisClient
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Where a [RedisLink] and a [VersionedHash] say what they do. `debug` is for what is only noise when all is well. */
interface RedisLog {
    fun info(message: String)
    fun warn(message: String, error: Throwable? = null)
    fun debug(message: String)
}

/**
 * A connection to Redis that is kept: it listens on [channels] and offers [commands] while it is connected, and tries
 * again, 1 second later and then up to 30 seconds apart, until [close]. It runs on a thread of its own, so nothing
 * here waits for Redis to answer.
 *
 * Two Redis connections are made, because a connection that subscribes can do nothing else: one waits on the channels,
 * the other is [commands]. [Listener.connected] runs once the subscription is made, which is when nothing that happens
 * from then on can be missed; do the first read of whatever is kept in Redis there.
 *
 * An outage is worth one warning, and the retries after it are only noise until it ends, so they go to
 * [RedisLog.debug]. [whenDown] says what happens meanwhile ("log changes are read from the database until it is back"),
 * as part of that warning. A closed link stays quiet for good; a new one takes its place when the settings change.
 */
class RedisLink(
    private val config: RedisConfig,
    private val channels: List<String>,
    private val log: RedisLog,
    private val threadName: String,
    private val whenDown: String,
    private val listener: Listener,
) : AutoCloseable {
    /** Lifecycle and message callbacks invoked by [RedisLink] as its pub/sub subscription connects, receives messages, and closes. */
    interface Listener {
        /** The subscription is made and [commands] works. */
        fun connected() {}

        /** A message was published on [channel]. */
        fun message(channel: String, message: String)

        /** The connection ended, whether it was lost or [close]d, or could not be made. */
        fun disconnected() {}
    }

    private val uniqueChannels = channels.distinct()

    init {
        require(uniqueChannels.isNotEmpty()) { "RedisLink requires at least one channel" }
    }

    private val address = HostAndPort(config.host, config.port)
    private val started = AtomicBoolean(false)
    private val closeLock = Any()

    @Volatile
    private var running = true

    /** Commands go through this; null while there is no connection. */
    @Volatile
    var commands: RedisClient? = null
        private set

    /** Whether Redis has been reached, or has failed to be, since this started; what decides how loudly something done without it is logged. */
    @Volatile
    var attempted = false
        private set

    @Volatile
    private var subscription: JedisPubSub? = null

    @Volatile
    private var subscriber: Jedis? = null

    @Volatile
    private var thread: Thread? = null

    /** Whether Redis is currently connected and ready to accept commands. */
    val connected: Boolean get() = commands != null

    /** Starts the background daemon thread managing the Redis subscription and reconnect loop (idempotent). */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        thread = thread(isDaemon = true, name = threadName) { loop() }
    }

    private fun loop() {
        var wait = 1L
        var down = false
        var attempt = 0
        var reached = false
        val channelArray = uniqueChannels.toTypedArray()
        @Suppress("DEPRECATION")
        val commandConfig = DefaultJedisClientConfig.builder()
            .user(config.username.ifEmpty { null })
            .password(config.password.ifEmpty { null })
            .ssl(config.ssl)
            .connectionTimeoutMillis(5_000)
            .socketTimeoutMillis(5_000)
            .build()
        @Suppress("DEPRECATION")
        val subConfig = DefaultJedisClientConfig.builder()
            .user(config.username.ifEmpty { null })
            .password(config.password.ifEmpty { null })
            .ssl(config.ssl)
            .connectionTimeoutMillis(5_000)
            .socketTimeoutMillis(5_000)
            .autoNegotiateProtocol(false)
            .build()
        while (running) {
            attempt++
            log.debug("Connecting to Redis at ${config.address} (attempt $attempt)")
            var client: RedisClient? = null
            try {
                // Subscribing holds its connection, which waits on the channels for as long as it likes: Jedis lifts the
                // timeout for that, so the one set here still ends a login that is never answered.
                Jedis(address, subConfig).use { sub ->
                    synchronized(closeLock) {
                        if (!running) return
                        subscriber = sub
                    }
                    val pubsub = object : JedisPubSub() {
                        override fun onSubscribe(channel: String, subscribedChannels: Int) {
                            // Closed while connecting: this one is not wanted any more.
                            if (!running) return unsubscribe()
                            if (subscribedChannels < uniqueChannels.size) return
                            val built = RedisClient.builder().hostAndPort(address).clientConfig(commandConfig).build()
                            val closeBuilt = synchronized(closeLock) {
                                if (!running) {
                                    true
                                } else {
                                    client = built
                                    // After subscribing, so that nothing published in between is missed.
                                    commands = built
                                    false
                                }
                            }
                            if (closeBuilt) {
                                try { built.close() } catch (_: Throwable) {}
                                return unsubscribe()
                            }
                            wait = 1
                            down = false
                            attempt = 0
                            reached = true
                            attempted = true
                            log.info("Connected to Redis at ${config.address}, listening on ${uniqueChannels.joinToString()}")
                            if (running) runCatching { listener.connected() }.onFailure { log.warn("Redis connected listener failed", it) }
                        }

                        override fun onMessage(channel: String, message: String) {
                            if (running) runCatching { listener.message(channel, message) }
                                .onFailure { log.warn("Redis message listener failed on $channel", it) }
                        }
                    }
                    synchronized(closeLock) {
                        if (!running) return
                        subscription = pubsub
                    }
                    sub.subscribe(pubsub, *channelArray)
                }
            } catch (e: Exception) {
                if (running) {
                    val why = generateSequence<Throwable>(e) { it.cause }.last().message ?: e.javaClass.simpleName
                    when {
                        reached -> log.warn("Lost the connection to Redis at ${config.address} ($why); $whenDown. Reconnecting, quietly after that until it is back")
                        down -> log.debug("Redis at ${config.address} is still not reachable ($why); trying again in ${wait}s")
                        AUTH_ERROR.containsMatchIn(why) -> log.warn("Redis at ${config.address} turned down the login ($why); check redis.username and redis.password. $whenDown. Trying again in ${wait}s, and quietly after that")
                        else -> log.warn("Redis at ${config.address} is not reachable ($why); $whenDown. Trying again in ${wait}s, and quietly after that until it is back")
                    }
                    down = true
                    reached = false
                    attempted = true
                }
            } finally {
                synchronized(closeLock) {
                    client.also {
                        client = null
                        commands = null
                        subscription = null
                        subscriber = null
                    }
                }?.let { try { it.close() } catch (_: Throwable) {} }
                try { listener.disconnected() } catch (_: Throwable) {}
            }
            if (!running) return
            try {
                Thread.sleep(wait * 1000)
            } catch (_: InterruptedException) {
                return
            }
            wait = minOf(wait * 2, 30)
        }
    }

    override fun close() {
        val sub: Jedis?
        val pubsub: JedisPubSub?
        synchronized(closeLock) {
            running = false
            sub = subscriber
            pubsub = subscription
            commands = null
            subscriber = null
            subscription = null
        }
        try { pubsub?.unsubscribe() } catch (_: Throwable) {}
        try { sub?.close() } catch (_: Throwable) {}
        thread?.interrupt()
    }

    private companion object {
        val AUTH_ERROR = Regex("WRONGPASS|NOAUTH|NOPERM|invalid username-password|AUTH", RegexOption.IGNORE_CASE)
    }
}
