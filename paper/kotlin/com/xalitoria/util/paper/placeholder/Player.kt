package com.xalitoria.util.paper.placeholder

import com.xalitoria.util.paper.SenderPlayer
import com.xalitoria.util.paper.TargetPlayer
import com.xalitoria.util.paper.isVisibleTo
import com.xalitoria.util.color.resolver.BukkitCodeResolver
import com.xalitoria.util.color.resolver.BukkitColorResolver
import com.xalitoria.util.color.resolver.BukkitDecorResolver
import com.xalitoria.util.color.resolver.HexColorResolver
import com.xalitoria.util.color.resolver.TemplateColorResolver
import com.xalitoria.util.color.resolver.TemplateGradientResolver
import com.xalitoria.util.message.PLAIN
import com.xalitoria.util.strings.Placeholderable
import com.xalitoria.util.strings.escapeTagOpenings
import com.xalitoria.util.strings.verbatim
import com.xalitoria.util.paper.serial.xData
import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.NamespacedKey
import org.bukkit.OfflinePlayer
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.Damageable
import org.bukkit.potion.PotionEffectType
import kotlin.uuid.toKotlinUuid

/**
 * Hook point for expanding player and relational player placeholders.
 *
 * Defaults to [Player.placeholderable]; hooks such as PlaceholderAPI can replace [parser] and [relParser].
 */
object PlayerPlaceholder {
    /** Single-player placeholder expansion callback. */
    @Volatile var parser: (Player?, String) -> String = { player, text ->
        if (player == null) text else applyOnlinePlaceholders(player, text, "player_")
    }

    /** Relational sender/target placeholder expansion callback (single pass so sender values cannot trigger target keys). */
    @Volatile var relParser: (SenderPlayer?, TargetPlayer?, String) -> String = { sender, target, text ->
        when {
            sender == null && target == null -> text
            sender != null && target == null -> applyOnlinePlaceholders(sender, text, "sender_")
            sender == null && target != null -> applyOnlinePlaceholders(target, text, "target_")
            '{' !in text -> text
            else -> {
                val senderState = LazyPlayerState(sender!!)
                val targetState = LazyPlayerState(target!!)
                PlayerValues.fillPair(text, "sender_", "target_") { prefix, key, raw ->
                    if (prefix == "sender_") senderState.resolve(key, raw) else targetState.resolve(key, raw)
                }
            }
        }
    }

    /** Expands placeholders in [text] for [player] via [parser]. */
    fun set(player: Player?, text: String): String = parser(player, text)

    /** Expands relational placeholders in [text] for [sender] and [target] via [relParser]. */
    fun setRelational(sender: SenderPlayer?, target: TargetPlayer?, text: String): String = relParser(sender, target, text)
}

private val LEGACY = LegacyComponentSerializer.legacySection()

/**
 * What a player who is not online has, so a text can be filled for one: `{player_name}`, `{player_uuid}`, `{player_uuid_dashed}`,
 * `{player_has_played_before}`, `{player_online}`, `{player_is_whitelisted}`, `{player_is_banned}`, `{player_is_op}`,
 * `{player_first_join}` and `{player_first_played}` (milliseconds), `{player_first_join_date}` and `{player_first_played_formatted}`
 * (`MM/dd/yy HH:mm:ss`), the same for `last_join` and `last_played`, and `{player_bed_x}`, `_y`, `_z` and `_world`.
 * [Player.placeholderable] has all of these and what only a player who is online has.
 */
val OfflinePlayer.placeholderable: Placeholderable get() {
    val player = this
    return object : Placeholderable {
        override val placeholderPrefix: String get() = "player_"
        override fun setPlaceholders(message: String, prefix: String): String {
            var respawnFetched = false
            var respawn: Location? = null
            fun getRespawn(): Location? {
                if (!respawnFetched) {
                    respawnFetched = true
                    respawn = player.respawnLocation
                }
                return respawn
            }
            return PlayerValues.fill(message, prefix) { key, _ -> offline(player, key, ::getRespawn) }
        }
    }
}

/**
 * The placeholders of a player who is online, `{player_<name>}` (or another prefix). They are PlaceholderAPI's Player expansion
 * (`%player_<name>%`) under the same names, and a few more that were here first, so a text written for one fills with the other.
 * Booleans are `true` or `false`, a value that is not there is empty, and a name that is not known is left as written. A value is only
 * worked out when the text uses it. Like everything that reads a player, call it on their thread (their region on Folia).
 *
 * Where this differs from PlaceholderAPI, the name was here first and keeps what it had: `uuid` is without dashes (`uuid_dashed` has
 * them), `absorption` and `locale` are the value and the language tag (`en-US`) instead of a whole number and `en_US`, and `total_exp`
 * is the points the player has now (PlaceholderAPI's `current_exp`, which is also here). `server` and `servername` are not here: the
 * Player expansion only answers them with a notice that they moved.
 *
 * - Who: `name`, `display_name` (`displayname`), `display_name_plain`, `list_name`, `custom_name`, `uuid`, `uuid_dashed` (`unique_id`), `ip`,
 *   `locale`, `locale_short`, `locale_country`, `locale_display_country`, `locale_display_name`, `client_brand`, `game_mode` (`gamemode`),
 *   and what [OfflinePlayer.placeholderable] has.
 * - Where: `world`, `world_type`, `x`, `y`, `z` (the block), `x_long`, `y_long`, `z_long`, `yaw`, `pitch`, `direction`, `direction_xz`,
 *   `biome`, `biome_capitalized`, `light_level`, `block_underneath`, `compass_x`, `compass_y`, `compass_z`, `compass_world`, and `location_*`
 *   (see `LocationData`).
 * - Health: `health`, `health_rounded`, `health_scale`, `health_boost`, `has_health_boost`, `max_health`, `max_health_rounded`, `absorption`,
 *   `last_damage`, `food_level`, `saturation`, `max_air`, `remaining_air`, `no_damage_ticks`, `max_no_damage_ticks`, `has_potioneffect_<effect>`.
 * - Experience: `level`, `exp` (progress to the next level), `exp_to_level`, `current_exp`, `total_exp`.
 * - State: `is_flying`, `is_sneaking`, `is_sprinting`, `is_on_ground`, `is_sleeping`, `is_conversing`, `is_dead`, `is_leashed`, `is_inside_vehicle`,
 *   `allow_flight`, `can_pickup_items`, `walk_speed`, `fly_speed`, `sleep_ticks`, `has_permission_<permission>`.
 * - Items: `item_in_hand`, `item_in_hand_name`, `item_in_hand_data`, `item_in_hand_durability`, `item_in_hand_level_<enchantment>`, the same
 *   for `item_in_offhand`, `armor_<helmet|chestplate|leggings|boots>_<name|data|durability>`, `has_empty_slot` and `empty_slots`.
 * - Time: `time`, `time_offset`, `world_time`, `world_time_12`, `world_time_24`, `thunder_duration`, `weather_duration`, `ticks_lived`,
 *   `seconds_lived`, `minutes_lived`.
 * - Connection: `ping`, `colored_ping`, and `ping_<player>` and `colored_ping_<player>` for another player who is online (0 for one who is not).
 */
val Player.placeholderable: Placeholderable get() {
    val player = this
    return object : Placeholderable {
        override val placeholderPrefix: String get() = "player_"
        override fun setPlaceholders(message: String, prefix: String): String =
            applyOnlinePlaceholders(player, message, prefix)
    }
}

private class LazyPlayerState(private val player: Player) {
    private var cachedLoc: Location? = null
    private var cachedCompass: Location? = null
    private var respawnFetched = false
    private var cachedRespawn: Location? = null

    fun resolve(key: String, raw: String): String? {
        if (key.startsWith("location_")) {
            val subLen = "location_".length
            if (raw.length <= subLen) return null
            return loc().xData.resolvePlaceholder(key.substring(subLen), raw.substring(subLen))
        }
        return online(player, key, raw, ::loc, ::compass) ?: offline(player, key, ::respawn)
    }

    private fun loc(): Location = cachedLoc ?: player.location.also { cachedLoc = it }
    private fun compass(): Location = cachedCompass ?: player.compassTarget.also { cachedCompass = it }
    private fun respawn(): Location? {
        if (!respawnFetched) {
            respawnFetched = true
            cachedRespawn = player.respawnLocation
        }
        return cachedRespawn
    }
}

private fun applyOnlinePlaceholders(player: Player, message: String, prefix: String): String =
    if ('{' !in message) message else PlayerValues.fill(message, prefix, LazyPlayerState(player)::resolve)

private inline fun offline(player: OfflinePlayer, key: String, respawn: () -> Location?): String? = when (key) {
    "name" -> player.name.orEmpty()
    "uuid" -> player.uniqueId.toKotlinUuid().toHexString()
    "uuid_dashed", "unique_id" -> player.uniqueId.toString()
    "has_played_before" -> player.hasPlayedBefore().toString()
    "online" -> player.isOnline.toString()
    "is_whitelisted" -> player.isWhitelisted.toString()
    "is_banned" -> player.isBanned.toString()
    "is_op" -> player.isOp.toString()
    "first_played", "first_join" -> player.firstPlayed.toString()
    "first_played_formatted", "first_join_date" -> PlayerValues.date(player.firstPlayed)
    "last_played", "last_join" -> player.lastSeen.toString()
    "last_played_formatted", "last_join_date" -> PlayerValues.date(player.lastSeen)
    "bed_x" -> respawn()?.x?.toString().orEmpty()
    "bed_y" -> respawn()?.y?.toString().orEmpty()
    "bed_z" -> respawn()?.z?.toString().orEmpty()
    "bed_world" -> respawn()?.world?.name.orEmpty()
    else -> null
}

private inline fun online(player: Player, key: String, raw: String, loc: () -> Location, compass: () -> Location): String? {
    // The ones that carry a name of their own come first; the name is read as it was written.
    when {
        key.startsWith("has_permission_") -> return player.hasPermission(raw.substring("has_permission_".length)).toString()
        key.startsWith("has_potioneffect_") -> {
            val effectName = raw.substring("has_potioneffect_".length)
            val potion = NamespacedKey.fromString(effectName.lowercase(ROOT))
                ?.let { RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT)[it] }
                ?: (@Suppress("DEPRECATION") PotionEffectType.getByName(effectName.uppercase(ROOT)))
            return (potion?.let { player.hasPotionEffect(it) } ?: false).toString()
        }
        key.startsWith("item_in_hand_level_") -> return level(player.inventory.itemInMainHand, raw.substring("item_in_hand_level_".length))
        key.startsWith("item_in_offhand_level_") -> return level(player.inventory.itemInOffHand, raw.substring("item_in_offhand_level_".length))
        key.startsWith("colored_ping_") -> return Bukkit.getPlayerExact(raw.substring("colored_ping_".length))?.takeIf { it.isVisibleTo(player) }?.let { PlayerValues.coloredPing(it.ping) } ?: "0"
        key.startsWith("ping_") -> return (Bukkit.getPlayerExact(raw.substring("ping_".length))?.takeIf { it.isVisibleTo(player) }?.ping ?: 0).toString()
    }
    return when (key) {
        "display_name", "displayname" -> LEGACY.serialize(player.displayName()).sanitizeDisplayName()
        "display_name_plain" -> PLAIN.serialize(player.displayName()).verbatim()
        "list_name" -> LEGACY.serialize(player.playerListName()).sanitizeDisplayName()
        "custom_name" -> player.customName()?.let(LEGACY::serialize)?.sanitizeDisplayName() ?: player.name
        "ip" -> player.address?.address?.hostAddress.orEmpty()
        "game_mode", "gamemode" -> player.gameMode.name
        "locale" -> player.locale().toLanguageTag()
        "locale_short" -> player.locale().language
        "locale_country" -> player.locale().country
        "locale_display_country" -> player.locale().displayCountry
        "locale_display_name" -> player.locale().displayName
        "client_brand" -> player.clientBrandName?.verbatim() ?: "unknown"

        "world" -> player.world.name
        "world_type" -> when (player.world.environment) {
            NETHER -> "Nether"
            THE_END -> "The End"
            NORMAL -> "Overworld"
            else -> ""
        }
        "x" -> loc().blockX.toString()
        "y" -> loc().blockY.toString()
        "z" -> loc().blockZ.toString()
        "x_long" -> loc().x.toString()
        "y_long" -> loc().y.toString()
        "z_long" -> loc().z.toString()
        "yaw" -> loc().yaw.toString()
        "pitch" -> loc().pitch.toString()
        "direction" -> PlayerValues.direction(loc().yaw)
        "direction_xz" -> PlayerValues.directionXz(loc().yaw)
        "biome" -> loc().block.biome.key().value().uppercase(ROOT)
        "biome_capitalized" -> PlayerValues.capitalized(loc().block.biome.key().value())
        "light_level" -> loc().block.lightLevel.toString()
        "block_underneath" -> loc().block.getRelative(DOWN).type.name
        "compass_x" -> compass().x.toString()
        "compass_y" -> compass().y.toString()
        "compass_z" -> compass().z.toString()
        "compass_world" -> compass().world?.name.orEmpty()

        "health" -> player.health.toString()
        "health_rounded" -> Math.round(player.health).toString()
        "health_scale" -> player.healthScale.toString()
        "has_health_boost" -> player.hasPotionEffect(HEALTH_BOOST).toString()
        "health_boost" -> if (player.healthScale > 20) (player.healthScale - 20).toString() else "0"
        "max_health" -> maxHealth(player).toString()
        "max_health_rounded" -> Math.round(maxHealth(player)).toString()
        "absorption" -> player.absorptionAmount.toString()
        "last_damage" -> player.lastDamage.toString()
        "food_level" -> player.foodLevel.toString()
        "saturation" -> player.saturation.toString()
        "max_air" -> player.maximumAir.toString()
        "remaining_air" -> player.remainingAir.toString()
        "no_damage_ticks" -> player.noDamageTicks.toString()
        "max_no_damage_ticks" -> player.maximumNoDamageTicks.toString()

        "level" -> player.level.toString()
        "exp" -> player.exp.toString()
        "exp_to_level" -> player.expToLevel.toString()
        "current_exp", "total_exp" -> player.calculateTotalExperiencePoints().toString()

        "is_flying" -> player.isFlying.toString()
        "is_sneaking" -> player.isSneaking.toString()
        "is_sprinting" -> player.isSprinting.toString()
        // Entity.isOnGround is deprecated on Player because the client controls it; keep reporting the Bukkit value.
        "is_on_ground" -> (@Suppress("DEPRECATION") player.isOnGround).toString()
        "is_sleeping" -> player.isSleeping.toString()
        "is_conversing" -> player.isConversing.toString()
        "is_dead" -> player.isDead.toString()
        "is_leashed" -> player.isLeashed.toString()
        "is_inside_vehicle" -> player.isInsideVehicle.toString()
        "allow_flight" -> player.allowFlight.toString()
        "can_pickup_items" -> player.canPickupItems.toString()
        "walk_speed" -> player.walkSpeed.toString()
        "fly_speed" -> player.flySpeed.toString()
        "sleep_ticks" -> player.sleepTicks.toString()

        "item_in_hand" -> player.inventory.itemInMainHand.type.name
        "item_in_hand_name" -> name(player.inventory.itemInMainHand)
        "item_in_hand_data" -> damage(player.inventory.itemInMainHand).toString()
        "item_in_hand_durability" -> durability(player.inventory.itemInMainHand).toString()
        "item_in_offhand" -> player.inventory.itemInOffHand.type.name
        "item_in_offhand_name" -> name(player.inventory.itemInOffHand)
        "item_in_offhand_data" -> damage(player.inventory.itemInOffHand).toString()
        "item_in_offhand_durability" -> durability(player.inventory.itemInOffHand).toString()
        "armor_helmet_name" -> name(player.inventory.helmet)
        "armor_helmet_data" -> damage(player.inventory.helmet).toString()
        "armor_helmet_durability" -> durability(player.inventory.helmet).toString()
        "armor_chestplate_name" -> name(player.inventory.chestplate)
        "armor_chestplate_data" -> damage(player.inventory.chestplate).toString()
        "armor_chestplate_durability" -> durability(player.inventory.chestplate).toString()
        "armor_leggings_name" -> name(player.inventory.leggings)
        "armor_leggings_data" -> damage(player.inventory.leggings).toString()
        "armor_leggings_durability" -> durability(player.inventory.leggings).toString()
        "armor_boots_name" -> name(player.inventory.boots)
        "armor_boots_data" -> damage(player.inventory.boots).toString()
        "armor_boots_durability" -> durability(player.inventory.boots).toString()
        "has_empty_slot" -> (player.inventory.firstEmpty() > -1).toString()
        "empty_slots" -> player.inventory.storageContents.count { it == null || it.type.isAir }.toString()

        "time" -> player.playerTime.toString()
        "time_offset" -> player.playerTimeOffset.toString()
        "world_time" -> player.world.time.toString()
        "world_time_24" -> PlayerValues.clock24(player.world.time)
        "world_time_12" -> PlayerValues.clock12(player.world.time)
        "thunder_duration" -> player.world.thunderDuration.toString()
        "weather_duration" -> player.world.weatherDuration.toString()
        "ticks_lived" -> player.ticksLived.toString()
        "seconds_lived" -> (player.ticksLived / 20).toString()
        "minutes_lived" -> (player.ticksLived / 20 / 60).toString()

        "ping" -> player.ping.toString()
        "colored_ping" -> PlayerValues.coloredPing(player.ping)
        else -> null
    }
}

private fun maxHealth(player: Player): Double = player.getAttribute(MAX_HEALTH)?.value ?: player.health

/**
 * The display name of [item], with its colors; empty for no item, air, and an item that has no name of its own. Anyone can name an item on
 * an anvil, so every `<` is escaped: the name cannot be a MiniMessage tag, whatever is done with the codes in it.
 */
private fun name(item: ItemStack?): String {
    if (item == null || item.type.isAir) return ""
    val meta = item.itemMeta ?: return ""
    return if (meta.hasDisplayName()) meta.displayName()?.let(LEGACY::serialize)?.sanitizeDisplayName().orEmpty() else ""
}

/** Strips literal ampersand/CMI color codes and escapes `<` tags while keeping Adventure-serialized `§` colors. */
internal fun String.sanitizeDisplayName(): String {
    if ('&' !in this && "{#" !in this) return escapeTagOpenings()
    var text = this
    while (true) {
        val stripped = TemplateGradientResolver.strip(text)
            .let(TemplateColorResolver::strip)
            .let(HexColorResolver::strip)
            .let(BukkitColorResolver::strip)
            .let(BukkitCodeResolver::strip)
            .let(BukkitDecorResolver::strip)
        if (stripped == text) return text.escapeTagOpenings()
        text = stripped
    }
}

/** How worn [item] is, in uses spent; 0 for no item, air, and what does not wear. */
private fun damage(item: ItemStack?): Int = if (item == null || item.type.isAir) 0 else (item.itemMeta as? Damageable)?.damage ?: 0

/** How many uses [item] has left; 0 for no item, air, and what does not wear. */
private fun durability(item: ItemStack?): Int {
    if (item == null || item.type.isAir) return 0
    val meta = item.itemMeta as? Damageable
    val most = if (meta != null && meta.hasMaxDamage()) meta.maxDamage else item.type.maxDurability.toInt()
    return (most - (meta?.damage ?: 0)).coerceAtLeast(0)
}

/** The level of the enchantment called [name] on [item]; 0 for one it does not have and one that does not exist. */
@Suppress("DEPRECATION")
private fun level(item: ItemStack, name: String): String {
    val enchant = NamespacedKey.fromString(name.lowercase(ROOT))
        ?.let { RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)[it] }
        ?: Enchantment.getByName(name.uppercase(ROOT))
    return (enchant?.let { item.getEnchantmentLevel(it) } ?: 0).toString()
}
