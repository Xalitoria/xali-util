package com.xalitoria.util.color.resolver

/**
 * Every format at once, each resolver in the order that keeps one from reading what another has written.
 *
 * - [legacy] is what the chat shows: gradients first, as they write codes the others convert.
 * - [component] writes gradients as legacy codes too and converts those together with the others, so that a gradient is
 *   one `<color:#RRGGBB>` per character, like every other hex color.
 * - [strip] does not remove gradient codes; use [TemplateGradientResolver] first for that.
 */
object AllColorResolver : ColorResolver() {
    override fun legacy(text: String): String = text
        .let(TemplateGradientResolver::legacy)
        .let(TemplateColorResolver::legacy)
        .let(HexColorResolver::legacy)
        .let(BukkitColorResolver::legacy)
        .let(BukkitCodeResolver::legacy)
        .let(BukkitDecorResolver::legacy)

    override fun component(text: String): String = text
        .let(TemplateGradientResolver::legacy)
        .let(MojangCodeResolver::component)
        .let(TemplateColorResolver::component)
        .let(HexColorResolver::component)
        .let(BukkitColorResolver::component)
        .let(BukkitDecorResolver::component)
        .let(BukkitCodeResolver::component)

    override fun strip(text: String): String = text
        .let(TemplateColorResolver::strip)
        .let(HexColorResolver::strip)
        .let(BukkitColorResolver::strip)
        .let(BukkitCodeResolver::strip)
        .let(BukkitDecorResolver::strip)
        .let(MojangCodeResolver::strip)
}
