import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.config.DatabaseType
import com.xalitoria.util.database.Databases
import com.xalitoria.util.database.inTransaction
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.io.TempDir

private object Owners : Table("owners") {
    val id = integer("id")
    override val primaryKey = PrimaryKey(id)
}

private object Pets : Table("pets") {
    val id = integer("id")
    val owner = reference("owner", Owners.id, onDelete = ReferenceOption.CASCADE)
    override val primaryKey = PrimaryKey(id)
}

/** The way every plugin opens its database. */
class DatabasesTest {
    @TempDir lateinit var folder: File

    private val opened = ArrayList<AutoCloseable>()

    @AfterTest fun close() = opened.forEach { it.close() }

    private fun pool(config: DatabaseConfig = DatabaseConfig(), readOnly: Boolean = false) =
        Databases.openPool("test-db", folder, config, readOnly = readOnly).also { opened.add(it) }

    @Test
    fun `a SQLite database is a file in the data folder, with one connection`() {
        val source = pool(DatabaseConfig(sqlite = DatabaseConfig.Sqlite("data/test.db")))
        assertEquals(1, source.maximumPoolSize)
        assertEquals("test-db", source.poolName)
        Databases.migrate(Databases.connect(source), Owners)
        assertTrue(folder.resolve("data/test.db").isFile)
    }

    @Test
    fun `readOnly opens SQLite without failing on setReadOnly`() {
        val source = pool(readOnly = true)
        assertFalse(source.isReadOnly)
        Databases.migrate(Databases.connect(source), Owners)
    }

    @Test
    fun `foreign keys are on, so a cascade happens`() {
        val database = Databases.connect(pool())
        Databases.migrate(database, Owners, Pets)
        transaction(database) {
            Owners.insert { it[id] = 1 }
            Pets.insert {
                it[id] = 10
                it[owner] = 1
            }
            Owners.deleteWhere { id eq 1 }
            assertEquals(0, Pets.selectAll().count())
        }
    }

    @Test
    fun `foreign keys are checked`() {
        val database = Databases.connect(pool())
        Databases.migrate(database, Owners, Pets)
        assertFailsWith<Exception> {
            transaction(database) {
                Pets.insert {
                    it[id] = 10
                    it[owner] = 99
                }
            }
        }
    }

    @Test
    fun `migrating again keeps what is there`() {
        val database = Databases.connect(pool())
        Databases.migrate(database, Owners)
        transaction(database) { Owners.insert { it[id] = 1 } }
        Databases.migrate(database, Owners)
        assertEquals(1L, transaction(database) { Owners.selectAll().count() })
    }

    @Test
    fun `a transaction runs off the caller's thread and gives back what it returns`() {
        val database = Databases.connect(pool())
        Databases.migrate(database, Owners)
        val caller = Thread.currentThread()
        val [thread, count] =
            runBlocking {
                database.inTransaction {
                    Owners.insert { it[id] = 1 }
                    Thread.currentThread() to Owners.selectAll().count()
                }
            }
        assertEquals(1L, count)
        assertTrue(thread !== caller)
    }

    @Test
    fun `a retry is checked`() {
        assertFailsWith<IllegalArgumentException> { Databases.Retry(0, 1, 2) }
        assertFailsWith<IllegalArgumentException> { Databases.Retry(3, 9, 2) }
        Databases.connect(pool(), Databases.Retry(8, 5, 60))
    }

    @Test
    fun `a remote database is at least the minimum pool`() {
        val settings =
            DatabaseConfig(type = "mariadb", remote = DatabaseConfig.Remote(poolSize = 1))
        assertEquals(
            2,
            Databases.poolConfig("remote", folder, settings, minimumRemotePool = 2).maximumPoolSize,
        )
        assertEquals(
            10,
            Databases.poolConfig(
                    "remote",
                    folder,
                    DatabaseConfig(type = "mysql"),
                    minimumRemotePool = 2,
                )
                .maximumPoolSize,
        )
        val pgSettings =
            DatabaseConfig(
                type = "postgresql",
                remote = DatabaseConfig.Remote(port = 5432, username = "postgres", poolSize = 1),
            )
        assertEquals(
            2,
            Databases.poolConfig("remote", folder, pgSettings, minimumRemotePool = 2)
                .maximumPoolSize,
        )
    }

    @Test
    fun `a remote database uses the driver, URL, options and readOnly flag of its type`() {
        val mariadb = Databases.poolConfig("m", folder, DatabaseConfig(type = "mariadb"), 1)
        assertEquals("org.mariadb.jdbc.Driver", mariadb.driverClassName)
        assertTrue(mariadb.jdbcUrl.startsWith("jdbc:mariadb://"))
        assertFalse(mariadb.isReadOnly)

        val mysql = Databases.poolConfig("m", folder, DatabaseConfig(type = "mysql"), 1)
        assertEquals("com.mysql.cj.jdbc.Driver", mysql.driverClassName)
        assertEquals("true", mysql.dataSourceProperties.getProperty("rewriteBatchedStatements"))

        val pg =
            Databases.poolConfig(
                "pg",
                folder,
                DatabaseConfig(
                    type = "postgresql",
                    remote =
                        DatabaseConfig.Remote(
                            host = "pg.example.com",
                            port = 5432,
                            database = "xali",
                            username = "postgres",
                            password = "secret",
                            useSsl = true,
                            poolSize = 6,
                        ),
                ),
                minimumRemotePool = 1,
                readOnly = true,
            ) {
                initializationFailTimeout = -1L
            }
        assertEquals("pg", pg.poolName)
        assertEquals("org.postgresql.Driver", pg.driverClassName)
        assertEquals("jdbc:postgresql://pg.example.com:5432/xali?sslmode=verify-full", pg.jdbcUrl)
        assertEquals("postgres", pg.username)
        assertEquals("secret", pg.password)
        assertEquals(6, pg.maximumPoolSize)
        assertTrue(pg.isReadOnly)
        assertEquals(-1L, pg.initializationFailTimeout)
        assertEquals("true", pg.dataSourceProperties.getProperty("reWriteBatchedInserts"))
        assertEquals("org.postgresql.Driver", Class.forName(pg.driverClassName).name)

        val pgAlias =
            Databases.poolConfig(
                "pg-alias",
                folder,
                DatabaseConfig(
                    type = "postgres",
                    remote = DatabaseConfig.Remote(port = 5432, useSsl = false),
                ),
                1,
            )
        assertEquals("jdbc:postgresql://localhost:5432/xali?sslmode=disable", pgAlias.jdbcUrl)
    }

    @Test
    fun `SQLite pool configures all pragmas and blocks path or JDBC injection`() {
        pool().connection.use { conn ->
            conn.createStatement().use { st ->
                st.executeQuery("PRAGMA foreign_keys").use {
                    assertEquals(1, it.apply { next() }.getInt(1))
                }
                st.executeQuery("PRAGMA busy_timeout").use {
                    assertEquals(5000, it.apply { next() }.getInt(1))
                }
                st.executeQuery("PRAGMA journal_mode").use {
                    assertEquals("wal", it.apply { next() }.getString(1).lowercase())
                }
                st.executeQuery("PRAGMA synchronous").use {
                    assertEquals(1, it.apply { next() }.getInt(1))
                }
                st.executeQuery("PRAGMA temp_store").use {
                    assertEquals(2, it.apply { next() }.getInt(1))
                }
            }
        }
        assertFailsWith<IllegalArgumentException> {
            Databases.poolConfig(
                "bad-path",
                folder,
                DatabaseConfig(sqlite = DatabaseConfig.Sqlite("../escape.db")),
                1,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Databases.poolConfig(
                "dot-path",
                folder,
                DatabaseConfig(sqlite = DatabaseConfig.Sqlite(".")),
                1,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            val badQuery = DatabaseConfig(sqlite = DatabaseConfig.Sqlite("ok.db?mode=ro"))
            Databases.poolConfig("bad-query", folder, badQuery, 1)
        }
        assertFailsWith<IllegalArgumentException> {
            DatabaseConfig.Remote(host = "db.example.com?allowLoadLocalInfile=true")
                .jdbcUrl(DatabaseType.MYSQL)
        }
        assertFailsWith<IllegalArgumentException> {
            DatabaseConfig.Remote(host = "(host=evil,allowLoadLocalInfile=true)")
                .jdbcUrl(DatabaseType.MYSQL)
        }
        assertFailsWith<IllegalArgumentException> {
            DatabaseConfig.Remote(database = "xali?allowMultiQueries=true")
                .jdbcUrl(DatabaseType.MARIADB)
        }
        assertFailsWith<IllegalArgumentException> {
            DatabaseConfig.Remote(host = "pg.example.com?socketFactory=evil")
                .jdbcUrl(DatabaseType.POSTGRESQL)
        }
        assertTrue(
            DatabaseConfig.Remote(host = "[::1]", useSsl = true)
                .jdbcUrl(DatabaseType.MYSQL)
                .endsWith("?sslMode=VERIFY_IDENTITY"),
        )
        assertTrue(
            DatabaseConfig.Remote(host = "localhost", useSsl = false)
                .jdbcUrl(DatabaseType.MYSQL)
                .endsWith("?sslMode=DISABLED"),
        )
        assertTrue(
            DatabaseConfig.Remote(host = "[::1]", port = 5432, useSsl = true)
                .jdbcUrl(DatabaseType.POSTGRESQL)
                .endsWith("?sslmode=verify-full"),
        )
    }
}
