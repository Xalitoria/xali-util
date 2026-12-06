package com.xalitoria.util.bukkit.placeholder

import com.xalitoria.util.message.Placeholderable
import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import org.bukkit.NamespacedKey
import org.bukkit.World
import kotlin.uuid.toKotlinUuid

/** Exposes this [World] as `{world_*}` placeholders (name, key, counts, weather, time, game rules, and `game_time_*`). */
val World.placeholderable get() = object : Placeholderable {
    override val placeholderPrefix: String get() = "world_"
    override fun setPlaceholders(message: String, prefix: String): String {
        if (!message.contains("{$prefix", ignoreCase = true)) return message
        var out = PlayerValues.fillIgnoreCase(message, prefix) { key, raw ->
            when {
                key.startsWith("game_rule_") -> {
                    val rule = raw.substring("game_rule_".length)
                    NamespacedKey.fromString(rule)
                        ?.let { RegistryAccess.registryAccess().getRegistry(RegistryKey.GAME_RULE)[it] }
                        ?.let { getGameRuleValue(it).toString() }
                }
                else -> when (key) {
                    "name" -> name
                    "key" -> this@placeholderable.key.asString()
                    "player_count" -> playerCount.toString()
                    "entity_count" -> entityCount.toString()
                    "chunk_count" -> chunkCount.toString()
                    "uuid" -> uid.toString()
                    "uuid_flat" -> uid.toKotlinUuid().toHexString()
                    "seed" -> seed.toString()
                    "difficulty" -> difficulty.name
                    "sea_level" -> seaLevel.toString()
                    "view_distance" -> viewDistance.toString()
                    "simulation_distance" -> simulationDistance.toString()
                    "is_hardcore" -> isHardcore.toString()
                    "is_day" -> isDayTime.toString()
                    "is_night" -> isDayTime.not().toString()
                    "is_raining" -> hasStorm().toString()
                    "is_thundering" -> isThundering.toString()
                    "time" -> time.toString()
                    "full_time" -> fullTime.toString()
                    else -> null
                }
            }
        }
        val gameTimePrefix = prefix + "game_time_"
        if (out.contains("{$gameTimePrefix", ignoreCase = true)) {
            out = gameTime.times(50).placeholderable.setPlaceholders(out, gameTimePrefix)
        }
        return out
    }
}
