package com.xalitoria.util.serial.message

import com.xalitoria.util.message.FAIL_COLOR
import com.xalitoria.util.message.PASS_COLOR
import com.xalitoria.util.message.Placeholderable
import kotlinx.serialization.Serializable

@Serializable
open class State(
    open val `true`: String? = "true",
    open val `false`: String? = "false",
) : Placeholderable {
    fun get(state: Boolean, prefix: String = placeholderPrefix): String? =
        if (state) {
            `true`?.let { PASS_COLOR + it }
        } else {
            `false`?.let { FAIL_COLOR + it }
        }?.let { setPlaceholders(it, prefix) }

    override fun setPlaceholders(message: String, prefix: String): String = message
        .replace("{${prefix}state}", message)
}
