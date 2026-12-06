package com.xalitoria.util.bukkit

import com.xalitoria.util.serial.UniqueId
import com.xalitoria.util.serial.toUuidOrNull
import org.bukkit.OfflinePlayer
import org.bukkit.Server
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.permissions.Permissible
import org.bukkit.plugin.Plugin
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType

/** Alias clarifying a [Player] acting as the sender in relational APIs. */
typealias SenderPlayer = Player

/** Alias clarifying a [Player] acting as the target in relational APIs. */
typealias TargetPlayer = Player

/** Alias clarifying a sender's serialized [UniqueId]. */
typealias SenderId = UniqueId

/** Alias clarifying a target's serialized [UniqueId]. */
typealias TargetId = UniqueId

/**
 * Returns `true` if the [Permissible] holds [permission], or if [permission] is `null` or empty.
 */
fun Permissible.hasPermission(permission: String?): Boolean = permission?.takeIf { it.isNotEmpty() }?.let(::hasPermission) != false

/** Returns `true` if the [Permissible] holds the dot-joined [permission] segments. */
fun Permissible.hasPermission(vararg permission: String): Boolean = permission.joinToString(".").let(::hasPermission)

/** Returns `true` if the [Permissible] holds at least one of [permissions]. */
fun Permissible.hasAnyPermission(vararg permissions: String): Boolean = permissions.any(::hasPermission)

/** Returns `true` if the [Permissible] holds at least one permission in [permissions]. */
fun Permissible.hasAnyPermission(permissions: List<String>): Boolean = permissions.any(::hasPermission)

/** Returns `true` if the [Permissible] holds `"$prefix.<suffix>"` for any entry in [suffixes]. */
fun Permissible.hasAnyPermission(prefix: String, suffixes: List<String>): Boolean = suffixes.any { hasPermission("$prefix.$it") }

/** Returns `true` if the [Permissible] holds `"$prefix.<alias>.$suffix"` for any entry in [aliases]. */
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

private val vanishCanSeeHandles = object : ClassValue<MethodHandle?>() {
    override fun computeValue(type: Class<*>): MethodHandle? = runCatching {
        val api = Class.forName("de.myzelyam.api.vanish.VanishAPI", false, type.classLoader)
        MethodHandles.publicLookup().findStatic(
            api,
            "canSee",
            MethodType.methodType(Boolean::class.javaPrimitiveType, Player::class.java, Player::class.java),
        )
    }.getOrNull()
}

private fun vanishApiCanSee(plugin: Plugin): MethodHandle? = vanishCanSeeHandles.get(plugin.javaClass)

private fun activeVanishPlugin(viewer: Player): Plugin? = runCatching {
    val pm = viewer.server.pluginManager
    (pm.getPlugin("PremiumVanish") ?: pm.getPlugin("SuperVanish"))?.takeIf { it.isEnabled }
}.getOrNull()

@PublishedApi
internal fun seesVanishedImpl(sender: CommandSender?): Boolean {
    if (sender !is Player) return true
    if (sender.hasPermission("pv.see") || sender.hasPermission("sv.see") ||
        sender.hasPermission("essentials.vanish.see") || sender.hasPermission("cmi.seevanished")
    ) return true
    // Test proxies/mocks may return null from getEffectivePermissions() despite Paper's @NotNull annotation.
    @Suppress("USELESS_ELVIS")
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
    val pv = activeVanishPlugin(viewer)
    if (pv != null) {
        val handle = vanishApiCanSee(pv) ?: return false
        return runCatching { handle.invoke(viewer, target) as Boolean }.getOrDefault(false)
    }
    return seesVanishedImpl(viewer)
}

@PublishedApi
internal fun visiblePlayersImpl(server: Server, viewer: CommandSender?): List<Player> {
    val online = server.onlinePlayers
    if (viewer !is Player) return ArrayList(online)
    val out = ArrayList<Player>(online.size)
    val viewerId = viewer.uniqueId
    var pvChecked = false
    var pvPlugin: Plugin? = null
    var pvHandle: MethodHandle? = null
    var fallbackSees: Boolean? = null
    for (target in online) {
        if (target.uniqueId == viewerId) {
            out.add(target)
            continue
        }
        if (!viewer.canSee(target)) continue
        if (!target.isVanished()) {
            out.add(target)
            continue
        }
        if (!pvChecked) {
            pvChecked = true
            pvPlugin = activeVanishPlugin(viewer)
            pvHandle = pvPlugin?.let(::vanishApiCanSee)
        }
        val visible = if (pvPlugin != null) {
            val h = pvHandle
            if (h != null) runCatching { h.invoke(viewer, target) as Boolean }.getOrDefault(false) else false
        } else {
            fallbackSees ?: seesVanishedImpl(viewer).also { fallbackSees = it }
        }
        if (visible) out.add(target)
    }
    return out
}

@PublishedApi
internal fun visiblePlayerNamesImpl(server: Server, viewer: CommandSender?): List<String> {
    val online = server.onlinePlayers
    if (viewer !is Player) return online.mapTo(ArrayList(online.size)) { it.name }
    val out = ArrayList<String>(online.size)
    val viewerId = viewer.uniqueId
    var pvChecked = false
    var pvPlugin: Plugin? = null
    var pvHandle: MethodHandle? = null
    var fallbackSees: Boolean? = null
    for (target in online) {
        if (target.uniqueId == viewerId) {
            out.add(target.name)
            continue
        }
        if (!viewer.canSee(target)) continue
        if (!target.isVanished()) {
            out.add(target.name)
            continue
        }
        if (!pvChecked) {
            pvChecked = true
            pvPlugin = activeVanishPlugin(viewer)
            pvHandle = pvPlugin?.let(::vanishApiCanSee)
        }
        val visible = if (pvPlugin != null) {
            val h = pvHandle
            if (h != null) runCatching { h.invoke(viewer, target) as Boolean }.getOrDefault(false) else false
        } else {
            fallbackSees ?: seesVanishedImpl(viewer).also { fallbackSees = it }
        }
        if (visible) out.add(target.name)
    }
    return out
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
inline fun Server.visiblePlayers(viewer: CommandSender?): List<Player> = visiblePlayersImpl(this, viewer)

/** The names of the online players on this server that [viewer] is allowed to see (see [isVisibleTo]). */
@Suppress("NOTHING_TO_INLINE")
inline fun Server.visiblePlayerNames(viewer: CommandSender?): List<String> = visiblePlayerNamesImpl(this, viewer)

/** The username, or the UUID for a player whose name isn't cached. */
val OfflinePlayer.nameOrId: String
    get() = name ?: uniqueId.toString()
