package com.xalitoria.util.color

import kotlin.text.RegexOption.DOT_MATCHES_ALL
import kotlin.text.RegexOption.IGNORE_CASE

/** MiniMessage negation sequence that clears every active text decoration. */
const val CLEAR = "<!obf><!b><!st><!u><!i>"

/** Prefix character for legacy ampersand color and decoration codes (`&`). */
const val COLOR_DELIM = '&'

/** Prefix character for shadow color codes (`^`). */
const val SHADOW_DELIM = '^'

/** Minecraft section sign (`§`) used in vanilla legacy formatting codes. */
const val SECTION = '\u00a7'

/** Matches section-sign color, hex (`§x§R...`), and decoration codes. */
val mojangCodeRegex = Regex("&x(?:&[0-9a-f]){6}|&[0-9a-fk-or]".replace('&', SECTION), IGNORE_CASE)

/** Matches section-sign color and hex codes, excluding decoration/reset codes. */
val mojangColorRegex = Regex("&x(?:&[0-9a-f]){6}|&[0-9a-f]".replace('&', SECTION), IGNORE_CASE)

/** Matches ampersand color codes (`&0`–`&f`). */
val codeColorRegex = Regex("$COLOR_DELIM([0-9a-f])", IGNORE_CASE)

/** Matches caret shadow color codes (`^0`–`^f`). */
val codeShadowRegex = Regex("$SHADOW_DELIM([0-9a-f])", IGNORE_CASE)

/** Matches ampersand decoration and reset codes (`&k`–`&o`, `&r`). */
val codeDecorRegex = Regex("$COLOR_DELIM([k-or])", IGNORE_CASE)

/** Matches Bukkit hex color codes (`&x&R&R&G&G&B&B` and `&x&R&G&B`). */
val bukkitColorRegex = Regex("${COLOR_DELIM}x((?:(?:$COLOR_DELIM[0-9a-f]){3}){1,2})", IGNORE_CASE)

/** Matches Bukkit-style hex shadow color codes (`^x^R...`, with optional alpha nibbles). */
val bukkitShadowRegex = Regex("${SHADOW_DELIM}x((?:(?:$SHADOW_DELIM[0-9a-f]){3,4}){1,2})", IGNORE_CASE)

/** Matches `#RGB` / `#RRGGBB` ampersand hex color codes (`&#RRGGBB`, `&#RGB`). */
val hexColorRegex = Regex("$COLOR_DELIM#((?:[0-9a-f]{3}){1,2})", IGNORE_CASE)

/** Matches caret hex shadow color codes (`^#RGB`, `^#RGBA`, `^#RRGGBB`, `^#RRGGBBAA`). */
val hexShadowRegex = Regex("$SHADOW_DELIM#((?:[0-9a-f]{3,4}){1,2})", IGNORE_CASE)

/** Pattern for a named or hex color token inside `{#...}` CMI-style tags. */
const val namedColorPattern = "[0-9a-z]{3,}+"

/** Matches standalone CMI-style color tags (`{#name}` or `{#RRGGBB}`). */
val namedColorRegex = Regex("\\{#($namedColorPattern)}", IGNORE_CASE)

/** Matches multi-stop gradient separator tags (`{#color<>}`). */
val namedColorSeparatorRegex = Regex("\\{#($namedColorPattern)<>}", IGNORE_CASE)

/** Matches CMI-style gradient spans (`{#start>}text{#end<}`). */
val namedColorGradientRegex = Regex("\\{#($namedColorPattern)>}(.*?)\\{#($namedColorPattern)<}", [IGNORE_CASE, DOT_MATCHES_ALL])

/** Matches any standalone CMI-style gradient marker (`{#color>}`, `{#color<}`, or `{#color<>}`). */
val namedColorGradientMarkerRegex = Regex("\\{#($namedColorPattern)(?:<>|[<>])}", IGNORE_CASE)

/** Matches escaped `<` characters inside gradient stop tags (`\<}` / `\<>}`). */
val namedColorGradientEscapeRegex = Regex("\\\\<(?=>?})")

/** A MiniMessage tag such as `<bold>`, `</red>` or `<click:open_url:...>`; a gradient leaves these uncolored. */
val miniTagRegex = Regex("<[/!]?[a-z#][^<>]*>", IGNORE_CASE)

/** Matches Markdown-style `[label](target)` link pairs without spanning across adjacent links. */
val messageLinkRegex = Regex("(\\[[^\\]]+])(\\([^)]+\\))", IGNORE_CASE)

/** Matches MiniMessage `<obf>` / `<obfuscated>` opening and closing tags. */
val mmObfuscatedRegex = Regex("<[\\\\/]?obf(?:uscated)?>")

/** Matches MiniMessage `<b>` / `<bold>` opening and closing tags. */
val mmBoldRegex = Regex("<[\\\\/]?b(?:old)?>")

/** Matches MiniMessage `<st>` / `<strikethrough>` opening and closing tags. */
val mmStrikethroughRegex = Regex("<[\\\\/]?st(?:rikethrough)?>")

/** Matches MiniMessage `<u>` / `<underlined>` opening and closing tags. */
val mmUnderlineRegex = Regex("<[\\\\/]?u(?:nderlined)?>")

/** Matches MiniMessage `<i>` / `<em>` / `<italic>` opening and closing tags. */
val mmItalicRegex = Regex("<[\\\\/]?(?:italic|i|em)>")

/** Matches MiniMessage `<reset>` opening and closing tags. */
val mmResetRegex = Regex("<[\\\\/]?reset>")
