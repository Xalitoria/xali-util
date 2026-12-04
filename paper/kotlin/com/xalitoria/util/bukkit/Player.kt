package com.xalitoria.util.bukkit

import com.xalitoria.util.serial.UniqueId
import com.xalitoria.util.serial.toUuidOrNull
import org.bukkit.OfflinePlayer
import org.bukkit.Server
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.permissions.Permissible
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap

typealias SenderPlayer = Player
typealias TargetPlayer = Player
typealias SenderId = UniqueId
typealias TargetId = UniqueId

/**
 * @return `true` if the [Permissible] has the permission or [permission] is `null` or empty
 */
fun Permissible.hasPermission(permission: String?): Boolean = permission?.takeIf { it.isNotEmpty() }?.let(::hasPermission) != false
fun Permissible.hasPermission(vararg permission: String): Boolean = permission.joinToString(".").let(::hasPermission)
fun Permissible.hasAnyPermission(vararg permissions: String): Boolean = permissions.any(::hasPermission)
fun Permissible.hasAnyPermission(permissions: List<String>): Boolean = permissions.any(::hasPermission)
fun Permissible.hasAnyPermission(prefix: String, suffixes: List<String>): Boolean = suffixes.any { hasPermission("$prefix.$it") }
fun Permissible.hasAnyPermission(prefix: String, aliases: List<String>, suffix: String): Boolean =
    aliases.any { hasPermission("$prefix.$it.$suffix") }

/** The player who is online with this UUID or exact username, or `null`. */
fun Server.findOnlinePlayer(input: String): Player? =
    input.toUuidOrNull()?.let { getPlayer(it) } ?: getPlayerExact(input)

/** The player seen on this server (online, or played before) with this UUID or exact username, never asked of Mojang. */
fun Server.findKnownPlayer(input: String): OfflinePlayer? {
    val uuid = input.toUuidOrNull()
    val player: OfflinePlayer? =
        if (uuid != null) getOfflinePlayer(uuid) else getPlayerExact(input) ?: getOfflinePlayerIfCached(input)
    return player?.takeIf { it.isOnline || it.hasPlayedBefore() }
}

/**
 * Whether this player is hidden by a vanish plugin: a `"vanished"` metadata value that is `true`, the convention
 * SuperVanish, PremiumVanish, Essentials and other vanish plugins follow.
 */
@Suppress("NOTHING_TO_INLINE")
inline fun Player.isVanished(): Boolean =
    getMetadata("vanished").any { it.asBoolean() }

private val vanishCanSeeCache: MutableMap<ClassLoader, Method?> =
    Collections.synchronizedMap(WeakHashMap())

private fun vanishApiCanSee(loader: ClassLoader): Method? {
    synchronized(vanishCanSeeCache) {
        if (vanishCanSeeCache.containsKey(loader)) return vanishCanSeeCache[loader]
    }
    val method = runCatching {
        Class.forName("de.myzelyam.api.vanish.VanishAPI", false, loader)
            .getMethod("canSee", Player::class.java, Player::class.java)
    }.getOrNull()
    synchronized(vanishCanSeeCache) { vanishCanSeeCache[loader] = method }
    return method
}

@PublishedApi
internal fun seesVanishedImpl(sender: CommandSender?): Boolean {
    if (sender !is Player) return true
    if (sender.hasPermission("pv.see") || sender.hasPermission("sv.see") ||
        sender.hasPermission("essentials.vanish.see") || sender.hasPermission("cmi.seevanished")
    ) return true
    val perms = sender.effectivePermissions
        ?: return (1..100).any { sender.hasPermission("pv.see.level$it") || sender.hasPermission("sv.see.level$it") }
    for (info in perms) {
        if (!info.value) continue
        val perm = info.permission
        val level = when {
            perm.startsWith("pv.see.level", ignoreCase = true) -> perm.substring("pv.see.level".length)
            perm.startsWith("sv.see.level", ignoreCase = true) -> perm.substring("sv.see.level".length)
            else -> continue
        }.toIntOrNull()
        if (level != null && level in 1..100) return true
    }
    return false
}

@PublishedApi
internal fun isVisibleToImpl(target: Player, viewer: CommandSender?): Boolean {
    if (viewer !is Player || viewer.uniqueId == target.uniqueId) return true
    if (!viewer.canSee(target)) return false
    if (!target.isVanished()) return true
    val pv = runCatching {
        val pm = viewer.server.pluginManager
        (pm.getPlugin("PremiumVanish") ?: pm.getPlugin("SuperVanish"))?.takeIf { it.isEnabled }
    }.getOrNull()
    if (pv != null) {
        val method = vanishApiCanSee(pv.javaClass.classLoader) ?: return false
        return runCatching { method.invoke(null, viewer, target) as Boolean }.getOrDefault(false)
    }
    return seesVanishedImpl(viewer)
}

/**
 * Whether this sender has permission to see vanished players (`pv.see`, `sv.see`, `pv.see.level<1..100>`,
 * `sv.see.level<1..100>`, `essentials.vanish.see`, or `cmi.seevanished`), for checks across servers where
 * [isVisibleTo] cannot be asked of a [Player] instance on another server. Always true for the console.
 */
@Suppress("NOTHING_TO_INLINE")
inline fun CommandSender?.seesVanished(): Boolean = seesVanishedImpl(this)

/**
 * Whether [viewer] may know this player is online: always true for the console (`null` or non-player) and for the
 * player themself, and for another player requires Bukkit's [Player.canSee] and, when this player [isVanished],
 * that SuperVanish/PremiumVanish (when loaded) or [seesVanished] lets [viewer] see them.
 */
@Suppress("NOTHING_TO_INLINE")
inline fun Player.isVisibleTo(viewer: CommandSender?): Boolean = isVisibleToImpl(this, viewer)

/** The online players on this server that [viewer] is allowed to see (see [isVisibleTo]). */
@Suppress("NOTHING_TO_INLINE")
inline fun Server.visiblePlayers(viewer: CommandSender?): List<Player> =
    onlinePlayers.filter { it.isVisibleTo(viewer) }

/** The names of the online players on this server that [viewer] is allowed to see (see [isVisibleTo]). */
@Suppress("NOTHING_TO_INLINE")
inline fun Server.visiblePlayerNames(viewer: CommandSender?): List<String> =
    onlinePlayers.filter { it.isVisibleTo(viewer) }.map { it.name }

/** The username, or the UUID for a player whose name isn't cached. */
val OfflinePlayer.nameOrId: String
    get() = name ?: uniqueId.toString()
