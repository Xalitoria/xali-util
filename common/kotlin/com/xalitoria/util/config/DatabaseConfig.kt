package com.xalitoria.util.config

import com.charleskorn.kaml.YamlComment
import com.xalitoria.util.strings.ValidationMessages
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The kinds of database a plugin can store its data in. */
enum class DatabaseType {
    SQLITE,
    MARIADB,
    MYSQL,
    POSTGRESQL;

    /**
     * MariaDB, MySQL and PostgreSQL are all reached over the network, with a host, a login and a
     * pool.
     */
    val isRemote: Boolean
        get() = this != SQLITE

    companion object {
        /**
         * The type named by [name] in any case (`postgres` is accepted as an alias for
         * [POSTGRESQL]). Throws [IllegalArgumentException] naming the choices when there is none.
         */
        fun of(name: String): DatabaseType {
            val trimmed = name.trim()
            if (trimmed.equals("postgres", ignoreCase = true)) return POSTGRESQL
            return entries.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
                ?: throw IllegalArgumentException(
                    "Unknown database type '$name': use one of ${entries.joinToString { it.name.lowercase() }}",
                )
        }
    }
}

/**
 * What the database section of a plugin's configuration holds. A plugin that needs more than
 * [DatabaseConfig] has (a server name, say) writes its own class and implements this, so the
 * helpers below work on it too.
 */
interface DatabaseSettings {
    /**
     * `sqlite`, `mariadb`, `mysql` or `postgresql` (`postgres`), in any case; see [databaseType].
     */
    val type: String

    /** Prepended to every table name. */
    val tablePrefix: String
    val sqlite: DatabaseConfig.Sqlite
    val remote: DatabaseConfig.Remote
}

/** [DatabaseSettings.type] as a [DatabaseType]. */
val DatabaseSettings.databaseType: DatabaseType
    get() = DatabaseType.of(type)

/**
 * Serializable `database` configuration section for either a local SQLite file or a remote MariaDB,
 * MySQL or PostgreSQL server. Holds settings only; each plugin supplies its own default prefix,
 * filename, and database name and opens connections via `util/database`.
 */
@Serializable
data class DatabaseConfig(
    @YamlComment(
        "Database types: sqlite, mariadb, mysql or postgresql (postgres). " +
            "Use mariadb for MariaDB: it has its own driver.",
    )
    override val type: String = "sqlite",
    @YamlComment(
        "Prepended to every table name: letters, digits and underscores. " +
            "Needs a restart; a new prefix means new, empty tables.",
    )
    @SerialName("table-prefix")
    override val tablePrefix: String = "xali_",
    override val sqlite: Sqlite = Sqlite(),
    @YamlComment("Remote database connection settings (MariaDB, MySQL or PostgreSQL).")
    override val remote: Remote = Remote(),
) : DatabaseSettings {

    /** A SQLite database: a file in the plugin's folder. */
    @Serializable data class Sqlite(val filename: String = "xali.db")

    /** A remote MariaDB, MySQL or PostgreSQL database. */
    @Serializable
    data class Remote(
        val host: String = "localhost",
        @YamlComment("Default ports: 3306 for MariaDB/MySQL, 5432 for PostgreSQL.")
        val port: Int = 3306,
        val database: String = "xali",
        @YamlComment("Typical defaults: root for MariaDB/MySQL, postgres for PostgreSQL.")
        val username: String = "root",
        val password: String = "",
        @SerialName("use-ssl") val useSsl: Boolean = false,
        @SerialName("pool-size") val poolSize: Int = 10,
    ) {
        /**
         * The JDBC URL for [type], which must be remote. MariaDB gets its own driver's URL:
         * Connector/J asks a MariaDB server for INFORMATION_SCHEMA columns it doesn't have and
         * fails before the schema is read.
         */
        fun jdbcUrl(type: DatabaseType): String {
            if (type == SQLITE) throw IllegalArgumentException(ValidationMessages.SQLITE_NO_HOST)
            require(port in 1..65535) { ValidationMessages.REMOTE_PORT_RANGE }
            require(isSafeJdbcHost(host)) { ValidationMessages.REMOTE_HOST_INVALID }
            require(isSafeJdbcDatabase(database)) { ValidationMessages.REMOTE_DATABASE_INVALID }
            return when (type) {
                MARIADB ->
                    "jdbc:mariadb://$host:$port/$database?sslMode=${if (useSsl) "verify-full" else "disable"}"
                MYSQL ->
                    "jdbc:mysql://$host:$port/$database?sslMode=${if (useSsl) "VERIFY_IDENTITY" else "DISABLED"}"
                POSTGRESQL ->
                    "jdbc:postgresql://$host:$port/$database?sslmode=${if (useSsl) "verify-full" else "disable"}"
                SQLITE -> throw IllegalArgumentException(ValidationMessages.SQLITE_NO_HOST)
            }
        }

        /** The JDBC driver class for [type], which must be remote. */
        fun driverClass(type: DatabaseType): String =
            when (type) {
                MARIADB -> "org.mariadb.jdbc.Driver"
                MYSQL -> "com.mysql.cj.jdbc.Driver"
                POSTGRESQL -> "org.postgresql.Driver"
                SQLITE -> throw IllegalArgumentException(ValidationMessages.SQLITE_NO_HOST)
            }
    }

    companion object {
        /** The only characters a table prefix may have, as it ends up in SQL. */
        val PREFIX: Regex = Regex("[A-Za-z0-9_]*")

        // Rejects JDBC URL / Connector/J / pgjdbc metacharacters
        // (including `(host=...,prop=...)` and multi-host lists).
        private const val FORBIDDEN_HOST_CHARS = "/?&#@\\(),=;'\""
        private const val FORBIDDEN_DATABASE_CHARS = "/?&#@\\(),=;'\":[]"

        private fun isSafeJdbcHost(value: String): Boolean {
            if (value.isBlank()) return false
            for (c in value) if (c in FORBIDDEN_HOST_CHARS || c.isWhitespace() || c.isISOControl())
                return false
            return true
        }

        private fun isSafeJdbcDatabase(value: String): Boolean {
            if (value.isBlank()) return false
            for (c in value) if (
                c in FORBIDDEN_DATABASE_CHARS || c.isWhitespace() || c.isISOControl()
            )
                return false
            return true
        }

        /**
         * Returns [prefix] if it is a valid [DatabaseSettings.tablePrefix], or throws an
         * [IllegalArgumentException] explaining what is wrong.
         */
        fun checkPrefix(prefix: String): String {
            require(PREFIX.matches(prefix)) { ValidationMessages.TABLE_PREFIX }
            return prefix
        }
    }
}
