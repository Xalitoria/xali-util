package com.xalitoria.util.config

import com.charleskorn.kaml.YamlComment
import com.xalitoria.util.strings.ValidationMessages
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The kinds of database a plugin can store its data in. */
enum class DatabaseType {
    SQLITE,
    MARIADB,
    MYSQL;

    /** MariaDB and MySQL are both reached over the network, with a host, a login and a pool. */
    val isRemote: Boolean get() = this != SQLITE

    companion object {
        /** The type named by [name] in any case. Throws [IllegalArgumentException] naming the choices when there is none. */
        fun of(name: String): DatabaseType = entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
            ?: throw IllegalArgumentException("Unknown database type '$name': use one of ${entries.joinToString { it.name.lowercase() }}")
    }
}

/**
 * What the database section of a plugin's configuration holds. A plugin that needs more than [DatabaseConfig] has
 * (a server name, say) writes its own class and implements this, so the helpers below work on it too.
 */
interface DatabaseSettings {
    /** `sqlite`, `mariadb` or `mysql`, in any case; see [databaseType]. */
    val type: String

    /** Prepended to every table name. */
    val tablePrefix: String
    val sqlite: DatabaseConfig.Sqlite
    val mysql: DatabaseConfig.Mysql
}

/** [DatabaseSettings.type] as a [DatabaseType]. */
val DatabaseSettings.databaseType: DatabaseType get() = DatabaseType.of(type)

/**
 * Serializable `database` configuration section for either a local SQLite file or a remote MariaDB/MySQL server.
 * Holds settings only; each plugin supplies its own default prefix, filename, and database name and opens connections
 * via `util/database`.
 */
@Serializable
data class DatabaseConfig(
    @YamlComment("Database types: sqlite, mariadb or mysql. Use mariadb for MariaDB: it has its own driver.")
    override val type: String = "sqlite",
    @YamlComment("Prepended to every table name: letters, digits and underscores. Needs a restart; a new prefix means new, empty tables.")
    @SerialName("table-prefix")
    override val tablePrefix: String = "xali_",
    override val sqlite: Sqlite = Sqlite(),
    @YamlComment("MariaDB/MySQL connection settings")
    override val mysql: Mysql = Mysql(),
) : DatabaseSettings {

    /** A SQLite database: a file in the plugin's folder. */
    @Serializable
    data class Sqlite(val filename: String = "xali.db")

    /** A MariaDB or MySQL database. */
    @Serializable
    data class Mysql(
        val host: String = "localhost",
        val port: Int = 3306,
        val database: String = "xali",
        val username: String = "root",
        val password: String = "",
        @SerialName("use-ssl")
        val useSsl: Boolean = false,
        @SerialName("pool-size")
        val poolSize: Int = 10,
    ) {
        /**
         * The JDBC URL for [type], which must be remote. MariaDB gets its own driver's URL: Connector/J asks a MariaDB
         * server for INFORMATION_SCHEMA columns it doesn't have and fails before the schema is read.
         */
        fun jdbcUrl(type: DatabaseType): String {
            if (type == SQLITE) throw IllegalArgumentException(ValidationMessages.SQLITE_NO_HOST)
            require(port in 1..65535) { ValidationMessages.MYSQL_PORT_RANGE }
            require(isSafeJdbcHost(host)) { ValidationMessages.MYSQL_HOST_INVALID }
            require(isSafeJdbcDatabase(database)) { ValidationMessages.MYSQL_DATABASE_INVALID }
            return when (type) {
                MARIADB -> "jdbc:mariadb://$host:$port/$database?sslMode=${if (useSsl) "verify-full" else "disable"}"
                MYSQL -> "jdbc:mysql://$host:$port/$database?sslMode=${if (useSsl) "VERIFY_IDENTITY" else "DISABLED"}"
                SQLITE -> throw IllegalArgumentException(ValidationMessages.SQLITE_NO_HOST)
            }
        }

        /** The JDBC driver class for [type], which must be remote. */
        fun driverClass(type: DatabaseType): String = when (type) {
            MARIADB -> "org.mariadb.jdbc.Driver"
            MYSQL -> "com.mysql.cj.jdbc.Driver"
            SQLITE -> throw IllegalArgumentException(ValidationMessages.SQLITE_NO_HOST)
        }
    }

    companion object {
        /** The only characters a table prefix may have, as it ends up in SQL. */
        val PREFIX = Regex("[A-Za-z0-9_]*")

        // Rejects JDBC URL / Connector/J address-list metacharacters (including `(host=...,prop=...)`).
        private const val FORBIDDEN_HOST_CHARS = "/?&#@\\(),=;'\""
        private const val FORBIDDEN_DATABASE_CHARS = "/?&#@\\(),=;'\":[]"

        private fun isSafeJdbcHost(value: String): Boolean {
            if (value.isBlank()) return false
            for (c in value) if (c in FORBIDDEN_HOST_CHARS || c.isWhitespace() || c.isISOControl()) return false
            return true
        }

        private fun isSafeJdbcDatabase(value: String): Boolean {
            if (value.isBlank()) return false
            for (c in value) if (c in FORBIDDEN_DATABASE_CHARS || c.isWhitespace() || c.isISOControl()) return false
            return true
        }

        /** [prefix] if it is a valid [DatabaseSettings.tablePrefix], otherwise an [IllegalArgumentException] saying what is wrong. */
        fun checkPrefix(prefix: String): String {
            require(PREFIX.matches(prefix)) { ValidationMessages.TABLE_PREFIX }
            return prefix
        }
    }
}
