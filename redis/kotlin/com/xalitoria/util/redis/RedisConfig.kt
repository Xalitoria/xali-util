package com.xalitoria.util.redis

import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.Serializable

/**
 * The `redis` section of a plugin's configuration: where Redis is and how to log in. A plugin names its own [prefix]
 * (`RedisConfig(prefix = "xalichat")`), so that every key and channel it uses starts with it and two plugins, or two
 * networks, do not meet in one Redis. Settings that are only the plugin's go next to this section, not in it.
 */
@Serializable
data class RedisConfig(
    @YamlComment("Shares data between the servers and the proxy through Redis. Every server and the proxy need the same host and prefix.", "false keeps everything local.")
    val enable: Boolean = false,
    val host: String = "localhost",
    val port: Int = 6379,
    @YamlComment("Leave empty when Redis has no ACL users.")
    val username: String = "",
    val password: String = "",
    val ssl: Boolean = false,
    @YamlComment("Starts every key and channel this plugin uses in Redis; change it to keep two networks apart.")
    val prefix: String = "xali",
) {
    /** `host:port`, for the log. */
    val address: String get() = "$host:$port"

    /** "no password", "password" or "password for <user>": what the log says about the login without saying the password. */
    val login: String get() = when {
        password.isEmpty() -> "no password"
        username.isEmpty() -> "password"
        else -> "password for $username"
    }
}
