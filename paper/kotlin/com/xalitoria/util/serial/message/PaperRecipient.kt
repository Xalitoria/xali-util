package com.xalitoria.util.serial.message

import com.xalitoria.util.bukkit.SenderPlayer
import com.xalitoria.util.bukkit.TargetPlayer
import com.xalitoria.util.bukkit.placeholder.PlayerPlaceholder
import com.xalitoria.util.message.send

fun Recipient.toSender(sender: SenderPlayer?, target: TargetPlayer?): String? =
    toSender?.let { PlayerPlaceholder.setRelational(sender, target, it) }

fun Recipient.toTarget(sender: SenderPlayer?, target: TargetPlayer?): String? =
    toTarget?.let { PlayerPlaceholder.setRelational(sender, target, it) }

fun Recipient.message(sender: SenderPlayer?, target: TargetPlayer?, format: String.() -> String = { this }) {
    sender?.send(toSender(sender, target)?.format())
    target?.send(toTarget(sender, target)?.format())
}
