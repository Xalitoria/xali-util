package com.xalitoria.util.database

import com.xalitoria.util.config.DatabaseSettings
import com.xalitoria.util.config.DatabaseType
import com.xalitoria.util.strings.ValidationMessages
import com.xalitoria.util.config.databaseType
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.v1.core.DatabaseConfig as ExposedConfig
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.migration.jdbc.MigrationUtils
import java.io.File
import javax.sql.DataSource

/**
 * Shared database bootstrap for Xali plugins: opens a HikariCP pool ([openPool]), wraps it in Exposed ([connect]), and
 * runs table migrations ([migrate]). Validate and store the table prefix with `DatabaseConfig.checkPrefix` before any
 * Exposed table object is first initialized.
 */
object Databases {
    /**
     * A pool for [settings]. A SQLite database is the file `sqlite.filename` in [dataFolder], with one connection, since SQLite has
     * a single writer, and with foreign keys on for every connection, which SQLite does not do unless it is asked (without it
     * a cascade does nothing). MariaDB and MySQL get `pool-size` connections, but at least [minimumRemotePool].
     */
    fun openPool(poolName: String, dataFolder: File, settings: DatabaseSettings, minimumRemotePool: Int = 1): HikariDataSource =
        HikariDataSource(poolConfig(poolName, dataFolder, settings, minimumRemotePool))

    /** What [openPool] opens the pool with. The pool connects when it is made, so a database that is down stops the plugin from enabling. */
    internal fun poolConfig(poolName: String, dataFolder: File, settings: DatabaseSettings, minimumRemotePool: Int): HikariConfig {
        val hikari = HikariConfig()
        val type = settings.databaseType
        if (type.isRemote) {
            val mysql = settings.mysql
            hikari.jdbcUrl = mysql.jdbcUrl(type)
            hikari.driverClassName = mysql.driverClass(type)
            hikari.username = mysql.username
            hikari.password = mysql.password
            hikari.maximumPoolSize = mysql.poolSize.coerceAtLeast(minimumRemotePool)
            hikari.keepaliveTime = 300_000L
            hikari.connectionTimeout = 10_000L
            if (type == DatabaseType.MYSQL) {
                hikari.addDataSourceProperty("cachePrepStmts", "true")
                hikari.addDataSourceProperty("prepStmtCacheSize", "250")
                hikari.addDataSourceProperty("prepStmtCacheSqlLimit", "2048")
                hikari.addDataSourceProperty("useServerPrepStmts", "true")
                hikari.addDataSourceProperty("rewriteBatchedStatements", "true")
            }
        } else {
            val rawName = settings.sqlite.filename
            require('?' !in rawName && rawName.isNotBlank()) { ValidationMessages.SQLITE_FILENAME_INVALID }
            val root = dataFolder.toPath().toAbsolutePath().normalize()
            val resolved = root.resolve(rawName).normalize()
            require(resolved.startsWith(root) && resolved != root) { ValidationMessages.SQLITE_FILENAME_OUTSIDE_DATA }
            val file = resolved.toFile()
            file.parentFile?.mkdirs()
            hikari.jdbcUrl = "jdbc:sqlite:${file.absolutePath}"
            hikari.driverClassName = "org.sqlite.JDBC"
            hikari.maximumPoolSize = 1
            hikari.addDataSourceProperty("foreign_keys", "true")
            hikari.addDataSourceProperty("busy_timeout", "5000")
            hikari.addDataSourceProperty("journal_mode", "WAL")
            hikari.addDataSourceProperty("synchronous", "NORMAL")
            hikari.addDataSourceProperty("temp_store", "MEMORY")
        }
        hikari.poolName = poolName
        return hikari
    }

    /**
     * The Exposed connection on [source]. A transaction that the database gives up on (the victim of a deadlock, say) is run
     * again as [retry] says, and as Exposed does by default (three times) when there is none.
     */
    fun connect(source: DataSource, retry: Retry? = null): Database =
        if (retry == null) Database.connect(source)
        else Database.connect(
            source,
            databaseConfig = ExposedConfig {
                defaultMaxAttempts = retry.attempts
                defaultMinRetryDelay = retry.minDelayMillis
                defaultMaxRetryDelay = retry.maxDelayMillis
            },
        )

    /**
     * Creates what is missing for [tables] in [database]: the tables, columns and indexes. The order is that of the references: a table
     * comes after the ones it points at. [onStatement] sees each statement before it runs. Statements that change nothing
     * (`CREATE TABLE IF NOT EXISTS`) run again on every start. What it cannot do (moving data) is not a migration this makes.
     */
    fun migrate(database: Database, vararg tables: Table, onStatement: (String) -> Unit = {}) {
        transaction(database) {
            MigrationUtils.statementsRequiredForDatabaseMigration(*tables, withLogs = false)
                .onEach(onStatement)
                .forEach { exec(it) }
        }
    }

    /** How often, and how soon after the last try, a transaction that fails is run again. */
    class Retry(val attempts: Int, val minDelayMillis: Long, val maxDelayMillis: Long) {
        init {
            require(attempts >= 1) { "attempts must be at least 1" }
            require(minDelayMillis in 0..maxDelayMillis) { "the delays must be 0 <= min <= max" }
        }
    }
}
