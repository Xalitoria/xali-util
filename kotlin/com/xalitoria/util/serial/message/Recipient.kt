package com.xalitoria.util.serial.message

import com.xalitoria.util.bukkit.SenderPlayer
import com.xalitoria.util.bukkit.TargetPlayer
import com.xalitoria.util.bukkit.placeholder.PlayerPlaceholder
import com.xalitoria.util.message.send
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
open class Recipient(
    @SerialName("to-sender")
    open val toSender: String?,
    @SerialName("to-target")
    open val toTarget: String?,
) {
    fun toSender(sender: SenderPlayer?, target: TargetPlayer?): String? =
        toSender?.let { PlayerPlaceholder.setRelational(sender, target, it) }
    fun toTarget(sender: SenderPlayer?, target: TargetPlayer?): String? =
        toTarget?.let { PlayerPlaceholder.setRelational(sender, target, it) }

    fun message(sender: SenderPlayer?, target: TargetPlayer?, format: String.() -> String = { this }) {
        sender?.send(toSender(sender, target)?.format())
        target?.send(toTarget(sender, target)?.format())
    }
}
