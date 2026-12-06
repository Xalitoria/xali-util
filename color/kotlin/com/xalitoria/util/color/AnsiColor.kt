package com.xalitoria.util.color

/** A color that can be represented as an RGB hex value and ANSI terminal escape sequences. */
interface AnsiColor {
    /** 24-bit RGB foreground color value (`0xRRGGBB`). */
    val hexFg: Int
    /** Optional packed background color value, or null when unspecified. */
    val hexBg: Int? get() = null
    /** ANSI escape sequence setting the terminal foreground color. */
    val ansiFg: String
    /** ANSI escape sequence setting the terminal background color. */
    val ansiBg: String
}
