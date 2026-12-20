package com.xalitoria.util.paper.message

import com.xalitoria.util.paper.SenderPlayer
import com.xalitoria.util.paper.TargetPlayer
import com.xalitoria.util.paper.placeholder.PlayerPlaceholder
import com.xalitoria.util.message.send
import com.xalitoria.util.serial.message.Recipient

/** Formats [Recipient.toSender] with Paper relational player placeholders, or returns `null` if silenced. */
fun Recipient.toSender(sender: SenderPlayer?, target: TargetPlayer?): String? =
    toSender?.let { PlayerPlaceholder.setRelational(sender, target, it) }

/** Formats [Recipient.toTarget] with Paper relational player placeholders, or returns `null` if silenced. */
fun Recipient.toTarget(sender: SenderPlayer?, target: TargetPlayer?): String? =
    toTarget?.let { PlayerPlaceholder.setRelational(sender, target, it) }

/** Sends both sides of this [Recipient] with relational player placeholders and [format] applied. */
fun Recipient.message(sender: SenderPlayer?, target: TargetPlayer?, format: String.() -> String = { this }) {
    sender?.send(toSender(sender, target)?.format())
    target?.send(toTarget(sender, target)?.format())
}
