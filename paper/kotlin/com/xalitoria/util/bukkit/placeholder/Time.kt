package com.xalitoria.util.bukkit.placeholder

import com.xalitoria.util.message.Placeholderable
import org.bukkit.entity.Player
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.text.RegexOption.IGNORE_CASE
import kotlin.time.Duration.Companion.milliseconds

val Long.placeholderable get() = object : Placeholderable {
    override val placeholderPrefix: String get() = "time_"
    override fun setPlaceholders(message: String, prefix: String): String =
        setPlaceholders(message, prefix, null)
    fun setPlaceholders(message: String, prefix: String = placeholderPrefix, player: Player?): String {
        if (!message.contains("{$prefix", ignoreCase = true)) return message
        val duration = this@placeholderable.milliseconds
        return PlayerValues.fillIgnoreCase(message, prefix) { key, raw ->
            when {
                key.startsWith("duration_") -> {
                    val format = raw.substring("duration_".length)
                    when (format.lowercase()) {
                        "years" -> duration.inWholeDays.div(365)
                        "months" -> duration.inWholeDays.mod(365).div(30)
                        "weeks" -> duration.inWholeDays.mod(30).div(7)
                        "days" -> duration.inWholeDays
                        "hours" -> duration.inWholeHours.mod(24)
                        "minutes" -> duration.inWholeMinutes.mod(60)
                        "seconds" -> duration.inWholeSeconds.mod(60)
                        "ticks" -> duration.inWholeMilliseconds.div(50).mod(20)
                        "milliseconds" -> duration.inWholeMilliseconds
                        else -> runCatching {
                            DateTimeFormatter.ofPattern(format, US)
                                .withZone(/* player.zoneId ?: */ ZoneOffset.systemDefault())
                                .format(Instant.ofEpochMilli(this@placeholderable))
                        }.getOrNull()
                    }?.toString()
                }
                else -> when (key) {
                    "years" -> duration.inWholeDays.div(365).toString()
                    "months" -> duration.inWholeDays.div(30).toString()
                    "weeks" -> duration.inWholeDays.div(7).toString()
                    "days" -> duration.inWholeDays.toString()
                    "hours" -> duration.inWholeHours.toString()
                    "minutes" -> duration.inWholeMinutes.toString()
                    "seconds" -> duration.inWholeSeconds.toString()
                    "ticks" -> duration.inWholeMilliseconds.div(50).toString()
                    "milliseconds" -> duration.inWholeMilliseconds.toString()
                    else -> null
                }
            }
        }.replace("{$prefix}", duration.inWholeMilliseconds.div(50).toString(), true)
    }
}
