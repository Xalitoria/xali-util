package com.xalitoria.util.message

import com.xalitoria.util.color.stripCmiGradients
import com.xalitoria.util.color.stripColors

/**
 * This text as a message argument shows as it is written: the color codes, CMI gradients and MiniMessage tags it holds
 * are taken out, since the message functions would otherwise read them as formatting. For text that comes from a file,
 * a command line or a network error rather than from the messages file.
 */
fun String.verbatim(): String = MINI.escapeTags(stripCmiGradients().stripColors())
