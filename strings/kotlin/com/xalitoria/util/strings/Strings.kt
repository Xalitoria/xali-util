package com.xalitoria.util.strings

/**
 * Compile-time-inlined English string constants shared across Xali plugins and utilities.
 *
 * Every property is a Kotlin `const val` so callers (including `@Serializable` `MessageConfig` defaults and
 * `const val HEAD` declarations) inline the exact literal at compile time with zero runtime overhead while
 * guaranteeing uniform wording, placeholders, and formatting across modules.
 */
object Heading {
    /** Gradient prefix shared by every plugin heading (`{#a0a>}&lXALI{#fff<}&f&l`). */
    const val PREFIX: String = "{#a0a>}&lXALI{#fff<}&f&l"

    /** Trailing separator after the uppercase module name (` &7>`). */
    const val SUFFIX: String = " &7>"

    /** Builds the standard plugin heading for [name] (e.g., `Heading.of("TAGS")`). */
    fun of(name: String): String = "$PREFIX$name$SUFFIX"
}

/** Shared English command message defaults inlined into plugin `MessageConfig` classes at compile time. */
object CommandMessages {
    /** Shown when the sender lacks the required permission node. */
    const val NO_PERMISSION: String = "You don't have permission to use this command."
    /** Shown when a player-only command is invoked from the console. */
    const val PLAYER_ONLY: String = "You must be a player to use this command."
    /** Fallback error shown when an unhandled failure occurs during command execution. */
    const val UNEXPECTED_ERROR: String = "An unexpected error occurred. Please try again."
    /** Shown when an offline/known player lookup fails. Placeholders: `{player}`. */
    const val PLAYER_NOT_FOUND: String = "No player called {player} has joined."
    /** Variant of [PLAYER_NOT_FOUND] using `{name}`. Placeholders: `{name}`. */
    const val PLAYER_NOT_FOUND_NAME: String = "No player called {name} has joined."
    /** Shown when an online-only player lookup fails. Placeholders: `{name}`. */
    const val PLAYER_NOT_ONLINE_NAME: String = "No online player called {name} was found."
    /** Shown when a numeric command argument fails to parse. Placeholders: `{input}`. */
    const val NOT_A_NUMBER: String = "{input} is not a number."
    /** Shown when a leaderboard period token is unrecognized. Placeholders: `{period}`. */
    const val UNKNOWN_PERIOD: String = "Unknown period: {period}"
    /** Shown for command syntax reminders. Placeholders: `{usage}`. */
    const val USAGE: String = "Usage: {usage}"
    /** Shown after a configuration reload succeeds. */
    const val RELOAD_PASS: String = "Configuration reloaded."
    /** Shown when a configuration reload fails. Placeholders: `{reason}`. */
    const val RELOAD_FAIL: String = "The configuration was not reloaded: {reason}"
    /** Shown when `/... admin debug` turns debug logging on. */
    const val DEBUG_ON: String = "Debug logging is on."
    /** Shown when `/... admin debug` turns debug logging off. */
    const val DEBUG_OFF: String = "Debug logging is off."
    /** Shown when shipped menu files already match the bundled defaults. */
    const val MENUS_CURRENT: String = "Nothing to reset: that is already the shipped version."
    /** Shown after restoring shipped XaliMenu `.conf` files. Placeholders: `{menus}`. */
    const val MENUS_RESET: String = "Reset to the shipped version: {menus}. A file that was there is kept beside it as .conf.bak."
    /** Shown when a requested shipped menu id does not exist. Placeholders: `{menu}`, `{available}`. */
    const val MENUS_UNKNOWN: String = "There is no menu {menu}. The menus: {available}."
    /** Variant of [MENUS_UNKNOWN] using `{name}` and `{menus}`. Placeholders: `{name}`, `{menus}`. */
    const val MENUS_UNKNOWN_BY_NAME: String = "There is no menu {name}. The menus: {menus}."
    /** Shown when XaliMenu is absent or disabled in config. */
    const val MENUS_UNAVAILABLE: String = "XaliMenu is not installed or menu.enabled is false."
    /** Standard colored suffix appended to a plugin heading for `/... help` (`&dHELP`). */
    const val HELP_TITLE: String = "&dHELP"
    /** Empty list placeholder item (`&8- &7none`). */
    const val NONE_ITEM: String = "&8- &7none"
}

/** Shared English period phrases inlined into leaderboard/time `MessageConfig` classes at compile time. */
object PeriodLabels {
    /** Calendar day label (`today`). */
    const val DAY: String = "today"
    /** Calendar week label (`this week`). */
    const val WEEK: String = "this week"
    /** Calendar month label (`this month`). */
    const val MONTH: String = "this month"
    /** Calendar year label (`this year`). */
    const val YEAR: String = "this year"
    /** Rolling 24-hour window label (`in the last 24 hours`). */
    const val ROLLING_DAY: String = "in the last 24 hours"
    /** Rolling 7-day window label (`in the last 7 days`). */
    const val ROLLING_WEEK: String = "in the last 7 days"
    /** Rolling 30-day window label (`in the last 30 days`). */
    const val ROLLING_MONTH: String = "in the last 30 days"
    /** Rolling 365-day window label (`in the last 365 days`). */
    const val ROLLING_YEAR: String = "in the last 365 days"
    /** All-time window label (`of all time`). */
    const val ALL: String = "of all time"
}

/** Shared English validation error messages inlined into config, database, and pagination checks at compile time. */
object ValidationMessages {
    /** Invalid `server-id` format error. */
    const val SERVER_ID: String = "server-id must be 1 to 64 letters, digits, dots, dashes or underscores"
    /** Error when calling remote-host helpers on a SQLite configuration. */
    const val SQLITE_NO_HOST: String = "SQLite has no host: it is a file"
    /** Invalid `database.table-prefix` character error. */
    const val TABLE_PREFIX: String = "database.table-prefix may only contain letters, digits and underscores"
    /** Out-of-range `database.remote.port` error. */
    const val REMOTE_PORT_RANGE: String = "database.remote.port must be between 1 and 65535"
    /** Invalid `database.remote.host` character error. */
    const val REMOTE_HOST_INVALID: String = "database.remote.host contains invalid characters"
    /** Invalid `database.remote.database` character error. */
    const val REMOTE_DATABASE_INVALID: String = "database.remote.database contains invalid characters"
    /** Blank or query-parameter-bearing `database.sqlite.filename` error. */
    const val SQLITE_FILENAME_INVALID: String = "database.sqlite.filename must not be blank or contain '?'"
    /** Path-traversal error when `database.sqlite.filename` escapes the plugin data folder. */
    const val SQLITE_FILENAME_OUTSIDE_DATA: String = "database.sqlite.filename must stay inside the data folder"
    /** Non-positive `perPage` pagination error. */
    const val PER_PAGE_POSITIVE: String = "perPage must be greater than 0"
}

/** Shared English time-unit defaults backing [TimeWords]. */
object TimeUnitLabels {
    /** Singular day unit (`day`). */
    const val DAY: String = "day"
    /** Plural day unit (`days`). */
    const val DAYS: String = "days"
    /** Singular hour unit (`hour`). */
    const val HOUR: String = "hour"
    /** Plural hour unit (`hours`). */
    const val HOURS: String = "hours"
    /** Singular minute unit (`minute`). */
    const val MINUTE: String = "minute"
    /** Plural minute unit (`minutes`). */
    const val MINUTES: String = "minutes"
    /** Singular second unit (`second`). */
    const val SECOND: String = "second"
    /** Plural second unit (`seconds`). */
    const val SECONDS: String = "seconds"
    /** Default separator between duration parts (`" "`). */
    const val SEPARATOR: String = " "
}
